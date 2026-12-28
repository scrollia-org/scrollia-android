package org.scrollia.app.account

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.scrollia.app.api.AccountApi
import org.scrollia.app.api.AccountRefused
import org.scrollia.app.database.ScrolliaDatabase
import org.scrollia.app.database.library.LibraryItem
import org.scrollia.app.database.progress.ProgressData
import org.scrollia.app.epub.EpubParser
import java.io.File
import java.util.Collections
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class AccountRepositoryTest {

    private data class Seen(val method: String, val path: String, val key: String?, val body: String)

    private val seen = Collections.synchronizedList(mutableListOf<Seen>())
    private var answer: (Seen) -> Pair<Int, String> = { 200 to "{}" }
    private lateinit var server: MockWebServer
    private lateinit var database: ScrolliaDatabase
    private lateinit var prefs: SharedPreferences
    private lateinit var accounts: AccountRepository
    private lateinit var epub: File

    @Before
    fun setup() {
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val call = Seen(
                        request.method, request.target, request.headers["Authorization"],
                        request.body?.utf8().orEmpty()
                    )
                    seen += call
                    val (status, body) = answer(call)
                    return MockResponse.Builder().code(status)
                        .addHeader("Location", "/elsewhere").body(body).build()
                }
            }
            start()
        }
        val context: Context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, ScrolliaDatabase::class.java)
            .allowMainThreadQueries().build()
        prefs = context.getSharedPreferences("test", Context.MODE_PRIVATE)
        accounts = repository()
        epub = File.createTempFile("book", ".epub").also(::writeEpub)
    }

    @After
    fun tearDown() {
        server.close()
        database.close()
        epub.delete()
    }

    private fun repository() = AccountRepository(
        AccountApi("http://127.0.0.1:${server.port}"), prefs, database.getLibraryDao(),
        database.getReaderDao(), EpubParser(), CoroutineScope(Dispatchers.IO)
    )

    /** Two chapters: 100 characters, and three paragraphs of 300. */
    private fun writeEpub(file: File) = ZipOutputStream(file.outputStream()).use { zip ->
        fun put(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry()
        }
        put("META-INF/container.xml", """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""")
        put("content.opf", """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="2.0"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>T</dc:title><dc:creator>A</dc:creator><dc:language>en</dc:language></metadata><manifest><item id="a" href="a.xhtml" media-type="application/xhtml+xml"/><item id="b" href="b.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="a"/><itemref idref="b"/></spine></package>""")
        fun page(vararg texts: String) = """<?xml version="1.0"?><html xmlns="http://www.w3.org/1999/xhtml"><head><title>x</title></head><body>${texts.joinToString("") { "<p>$it</p>" }}</body></html>"""
        put("a.xhtml", page("a".repeat(100)))
        put("b.xhtml", page("b".repeat(300), "c".repeat(300), "d".repeat(300)))
    }

    private fun add(edition: Int, imported: Boolean = false): Int = database.getLibraryDao()
        .insert(LibraryItem(edition, "T", "A", epub.path, 0, imported)).toInt()

    private fun signIn() = runTestBody {
        answer = { if (it.path == "/account") 200 to ACCOUNT else 200 to """{"books":[]}""" }
        accounts.signIn("abcd-efgh-jkmn-oil9")
        seen.clear()
    }

    @Test
    fun `without an account nothing is sent`() = runTestBody {
        val item = add(7)
        database.getReaderDao().insert(ProgressData(item, 1, progress = 0.5f))
        accounts.syncSoon()
        accounts.bringPosition(database.getLibraryDao().getItemById(item)!!)
        Thread.sleep(1_300)
        assertThat(seen).isEmpty()
    }

    @Test
    fun `a typed key is cleaned, checked and kept`() = runTestBody {
        signIn()
        assertThat(accounts.key.value).isEqualTo("ABCDEFGHJKMN0119")
        assertThat(accounts.account.value?.name).isEqualTo("Kind Ana")
        assertThat(repository().key.value).isEqualTo("ABCDEFGHJKMN0119")
        accounts.signOut()
        assertThat(repository().key.value).isNull()
    }

    @Test
    fun `a wrong key changes nothing`() = runTestBody {
        answer = { 401 to """{"detail":"key"}""" }
        try {
            accounts.signIn("nope")
            fail("accepted")
        } catch (exc: AccountRefused) {
            assertThat(exc.status).isEqualTo(401)
        }
        assertThat(accounts.key.value).isNull()
    }

    @Test
    fun `an account deleted elsewhere signs out here`() = runTestBody {
        signIn()
        answer = { 401 to """{"detail":"key"}""" }
        runCatching { accounts.load() }
        assertThat(accounts.key.value).isNull()
    }

    @Test
    fun `the key does not follow a redirect`() = runTestBody {
        signIn()
        answer = { if (it.path == "/elsewhere") 200 to ACCOUNT else 302 to "" }
        runCatching { accounts.load() }
        assertThat(seen.map { it.path }).containsExactly("/account")
    }

    @Test
    fun `sends the fraction of the text of catalog books only`() = runTestBody {
        signIn()
        val item = add(7)
        val own = add(8, imported = true)
        // First chapter behind: half of the chapters, a tenth of the text.
        database.getReaderDao().insert(ProgressData(item, 1, lastReadTime = 50, progress = 0.5f))
        database.getReaderDao().insert(ProgressData(own, 1, lastReadTime = 50, progress = 0.5f))
        accounts.sync()
        assertThat(seen.map { it.key }.toSet()).containsExactly("Bearer ABCDEFGHJKMN0119")
        assertThat(seen).hasSize(2)
        assertThat(seen.last().body)
            .isEqualTo("""{"books":[{"edition":7,"block":0,"fraction":0.1,"at":50}]}""")
    }

    @Test
    fun `brings a newer position before opening`() = runTestBody {
        signIn()
        val item = add(7)
        database.getReaderDao().insert(ProgressData(item, 0, lastReadTime = 50, progress = 0.2f))
        answer = { 200 to """{"books":[{"edition":7,"block":3,"fraction":0.4,"at":90}]}""" }
        accounts.bringPosition(database.getLibraryDao().getItemById(item)!!)
        val reading = database.getReaderDao().getReaderData(item)!!
        assertThat(listOf(reading.lastChapterIndex, reading.lastChapterItemIndex)).containsExactly(1, 1).inOrder()
        assertThat(reading.lastReadTime).isEqualTo(90)
        assertThat(reading.finished).isFalse()
        assertThat(database.getReaderDao().getAllReaderItems()).hasSize(1)
    }

    /** JUnit wants tests that return nothing. */
    private fun runTestBody(body: suspend CoroutineScope.() -> Unit) = runBlocking(block = body)

    private companion object {
        const val ACCOUNT = """{"name":"Kind Ana","avatar":"cat","speaks_from":null,"rules":true,"new":1}"""
    }
}
