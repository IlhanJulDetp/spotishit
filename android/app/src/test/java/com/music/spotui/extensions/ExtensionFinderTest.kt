/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 */
package com.music.spotui.extensions

import android.app.Application
import com.music.spotui.orpheon.OrpheonManifest
import com.music.spotui.orpheon.OrpheonPackage
import com.music.spotui.orpheon.OrpheonPackageStore
import com.music.spotui.orpheon.OrpheonRuntime
import com.music.spotui.plugin.host.PluginHost
import com.music.spotui.ui.extensions.searchText
import com.music.spotui.ui.extensions.storeListings
import com.music.spotui.ui.extensions.toDiscover
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Extensions of other developers: how they are found, kept and followed to newer versions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ExtensionFinderTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val packages = OrpheonPackageStore(app)
    private val kept = File(app.cacheDir, "found-${System.nanoTime()}.json")
    private val today = LocalDate.now().toString()
    private val web = ConcurrentHashMap<String, String>()
    private var nowMs = 1_000_000_000L

    @After
    fun tearDown() = packages.remove(ID)

    private fun finder() = ExtensionFinder(
        kept, { nowMs },
        read = { address -> web[address].also { if (it == DOWN) throw IOException("down") } },
        redirect = { address -> web["to:$address"] },
    )

    @Test
    fun `the three hosts are searched and a release is preferred to the present files`() = runBlocking {
        web[GITHUB] = """{"items":[${repo("one/a", 1, 5)},${repo("two/none", 2, 9)},${repo("three/copy", 3, 1)}]}"""
        web[GITLAB] = """[{"path_with_namespace":"group/sub/b","id":4,"namespace":{"id":40},"last_activity_at":"$today","star_count":2}]"""
        web[CODEBERG] = DOWN
        web["to:https://github.com/one/a/releases/latest"] = "https://github.com/one/a/releases/tag/v1.2"
        web["https://raw.githubusercontent.com/one/a/v1.2/manifest.json"] = manifest(2, "1.2.0")
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(3, "1.3.0")
        web["https://raw.githubusercontent.com/three/copy/HEAD/manifest.json"] = manifest(9, "9.0.0")
        web["https://gitlab.com/group/sub/b/-/raw/HEAD/manifest.json"] = manifest(1, "1.0.0", id = "org.example.b")

        val finder = finder()
        finder.refresh(emptyList(), everything = true)

        // One without a manifest is left out, and so is a copy under the same id with fewer stars.
        assertEquals(listOf("orpheon.$ID", "orpheon.org.example.b"), finder.found.map { it.id })
        val first = finder.found.first()
        assertEquals("v1.2", first.tag)
        assertEquals("address:https://github.com/one/a 1/10", first.origin.source)
        assertEquals("https://codeload.github.com/one/a/zip/refs/tags/v1.2", first.repository.archive(first.tag))

        // Kept for the next start; a host that is down leaves its extensions as they were.
        web[GITLAB] = DOWN
        nowMs += 7 * 3_600_000L
        val next = finder()
        next.load()
        assertEquals(2, next.found.size)
        next.refresh(emptyList(), everything = true)
        assertEquals(2, next.found.size)

        web[BLOCKED] = """{"blocked":[{"id":"$ID"},{"id":"org.example.b","sha256":["ab"]}],"flagged":[]}"""
        nowMs += 7 * 3_600_000L
        next.refresh(emptyList(), everything = true)
        assertEquals(listOf("orpheon.org.example.b"), next.found.map { it.id })
    }

    @Test
    fun `new and changed repositories are found within minutes`() = runBlocking {
        web[GITLAB] = "[]"
        web[CODEBERG] = """{"data":[]}"""
        nothingNamed()
        web[GITHUB] = """{"items":[${repo("one/a", 1, 5)}]}"""
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(1, "1.0.0")
        val finder = finder()
        finder.refresh(emptyList(), everything = true)
        assertEquals(listOf("1.0.0"), finder.found.map { it.manifest.version })

        // Without the topic, but named as an extension; the template and a page without a manifest are none.
        web[named("revera+extension")] = """{"items":[${repo("two/b", 2, 0)},${repo("two/site", 3, 9)},""" +
            repo("two/template", 4, 9).replaceFirst("{", "{\"is_template\":true,") + "]}"
        web["https://raw.githubusercontent.com/two/b/HEAD/manifest.json"] = manifest(1, "1.0.0", id = "org.example.b")
        web["https://raw.githubusercontent.com/two/template/HEAD/manifest.json"] = manifest(1, "1.0.0", id = "org.example.template")
        finder.refresh(emptyList(), everything = true)
        assertEquals("searched a moment ago", 1, finder.found.size)
        nowMs += 11 * 60_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals(listOf(ID, "org.example.b"), finder.found.map { it.manifest.id })

        // One that says it did not change is read again after six hours, one that changed at once.
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(2, "1.1.0")
        nowMs += 11 * 60_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals("1.0.0", finder.found.first().manifest.version)
        web[GITHUB] = """{"items":[${repo("one/a", 1, 5).replace("T10:", "T11:")}]}"""
        nowMs += 11 * 60_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals("1.1.0", finder.found.first().manifest.version)
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(3, "1.2.0")
        nowMs += 7 * 3_600_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals("1.2.0", finder.found.first().manifest.version)
    }

    @Test
    fun `an extension stays when a search leaves it out or is refused`() = runBlocking {
        web[GITLAB] = "[]"
        web[CODEBERG] = """{"data":[]}"""
        nothingNamed()
        web[GITHUB] = """{"items":[${repo("one/duet", 1, 5)},${repo("two/b", 2, 0)}]}"""
        web["https://raw.githubusercontent.com/one/duet/HEAD/manifest.json"] = manifest(1, "1.0.0")
        web["https://raw.githubusercontent.com/two/b/HEAD/manifest.json"] = manifest(1, "1.0.0", id = "org.example.b")
        val finder = finder()
        finder.refresh(emptyList(), everything = true)
        fun pages() = finder.found.map { it.repository.path }
        assertEquals(listOf("one/duet", "two/b"), pages())

        // One has a new name, and the other is not among the newest any more.
        web[GITHUB] = """{"items":[${repo("one/marea", 1, 5)}]}"""
        web["https://raw.githubusercontent.com/one/marea/HEAD/manifest.json"] = manifest(2, "2.0.0")
        nowMs += 11 * 60_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals(listOf("one/marea", "two/b"), pages())

        // A refused search loses nothing, and is repeated after a minute.
        web[GITHUB] = DOWN
        nowMs += 11 * 60_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals(listOf("one/marea", "two/b"), pages())
        web[GITHUB] = """{"items":[${repo("one/marea", 1, 5)},${repo("three/c", 3, 9)}]}"""
        web["https://raw.githubusercontent.com/three/c/HEAD/manifest.json"] = manifest(1, "1.0.0", id = "org.example.c")
        nowMs += 61_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals(listOf("three/c", "one/marea", "two/b"), pages())

        // Its developer took it away.
        web.remove("https://raw.githubusercontent.com/two/b/HEAD/manifest.json")
        nowMs += 7 * 3_600_000L
        finder.refresh(emptyList(), everything = true)
        assertEquals(listOf("three/c", "one/marea"), pages())
    }

    @Test
    fun `two extensions with the same id are both offered`() = runBlocking {
        web[GITHUB] = """{"items":[${repo("one/a", 1, 2)},${repo("two/b", 2, 0)},${repo("three/fork", 3, 0)}]}"""
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(1, "1.0.0")
        web["https://raw.githubusercontent.com/two/b/HEAD/manifest.json"] = manifest(7, "3.0.0").replace("Sample", "Other")
        web["https://raw.githubusercontent.com/three/fork/HEAD/manifest.json"] = manifest(1, "1.0.0")
        val host = PluginHost(app)
        OrpheonRuntime.resetForTest()
        OrpheonRuntime.initialize(app, host)
        val store = BundleExtensionStore(app, hostProvider = { host }, chartsEnabled = false, finder = finder())
        suspend fun rows(expected: List<String>) =
            withTimeout(20_000L) { store.state.first { state -> state.found.map { it.id } == expected } }.found

        store.refreshCatalog(force = false)
        val first = rows(listOf("orpheon.$ID", "orpheon.$ID@two/b"))
        assertEquals(listOf("Sample", "Other"), first.map { it.name })
        assertTrue("found by its address", "github.com/two/b" in first[1].searchText())

        // The one that is installed has the id, and the other one can still be chosen.
        val zip = File(app.cacheDir, "same-id.zip").also { zip(it, manifest(7, "3.0.0").replace("Sample", "Other")) }
        OrpheonRuntime.install(zip, "address:https://github.com/two/b").getOrThrow()
        try {
            val after = rows(listOf("orpheon.$ID@one/a", "orpheon.$ID"))
            assertEquals(listOf(ExtensionPhase.NotInstalled(true), ExtensionPhase.Installed), after.map { it.phase })
        } finally {
            OrpheonRuntime.remove(ID)
            OrpheonRuntime.resetForTest()
            host.close()
        }
    }

    @Test
    fun `an installed extension is followed in its own repository only`() = runBlocking {
        val installed = install("address:https://github.com/one/a")
        web["https://api.github.com/repos/one/a"] = repo("one/a", 1, 5)
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(1, "1.0.0")
        val finder = finder()

        finder.refresh(listOf(installed), everything = false)
        assertNull("nothing newer yet", finder.updateFor(installed))
        assertEquals("the numbers are noted", "1/10", PackageOrigin.of(installed)?.ids)

        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(2, "1.1.0")
        finder.refresh(listOf(installed), everything = false)
        assertEquals("1.1.0", finder.updateFor(installed)?.manifest?.version)

        // The same address, but the repository of somebody else.
        web["https://api.github.com/repos/one/a"] = repo("one/a", 77, 5)
        finder.refresh(listOf(installed), everything = false)
        assertNull(finder.updateFor(installed))

        // The repository has a new name.
        web["https://api.github.com/repos/one/a"] = repo("one/renamed", 1, 5)
        web["https://raw.githubusercontent.com/one/renamed/HEAD/manifest.json"] = manifest(3, "1.2.0")
        finder.refresh(listOf(installed), everything = false)
        assertEquals("1.2.0", finder.updateFor(installed)?.manifest?.version)

        assertNull("one from the catalog is not followed here", finder.updateFor(install("catalog:orpheon.$ID")))
    }

    @Test
    fun `the downloads of a repository are asked for once a day`() = runBlocking {
        web[GITHUB] = """{"items":[${repo("one/a", 1, 5)}]}"""
        web[GITLAB] = "[]"
        web[CODEBERG] = """{"data":[]}"""
        web["https://raw.githubusercontent.com/one/a/HEAD/manifest.json"] = manifest(1, "1.0.0")
        val finder = finder()
        finder.refresh(emptyList(), everything = true)
        val repository = ExtensionRepository.namedIn("Orpheon extension (https://github.com/One/a, GPL-3.0)")!!
        assertEquals(5, finder.stars()[repository.page.lowercase()])

        val asked = "https://api.github.com/repos/One/a/releases?per_page=100"
        fun releases(count: Int) = """[{"assets":[{"name":"extension.zip","download_count":$count},{"name":"notes.txt","download_count":90}]},""" +
            """{"assets":[{"name":"a.sxt","download_count":3}]},{}]"""
        web[asked] = DOWN
        assertNull("nothing is known yet", finder.downloads(repository))
        web[asked] = releases(4)
        assertEquals(7L, finder.downloads(repository))
        web[asked] = releases(10)
        assertEquals("not asked again so soon", 7L, finder.downloads(repository))
        assertEquals("kept for the next start", 7L, finder().run { load(); downloads(repository) })
        nowMs += 25 * 3_600_000L
        assertEquals(13L, finder.downloads(repository))
        assertNull("one that offers no extension", finder.downloads(ExtensionRepository.of("github.com/other/app")!!))
        assertNull(ExtensionRepository.namedIn("Your own WebDAV server"))
    }

    @Test
    fun `a version that wants more is recognized`() {
        val now = OrpheonManifest.parse(manifest(1, "1.0.0"))!!
        assertFalse(OrpheonManifest.parse(manifest(2, "1.1.0"))!!.asksMoreThan(now))
        assertTrue(OrpheonManifest.parse(manifest(2, "1.1.0", hosts = "\"a.example\",\"b.example\""))!!.asksMoreThan(now))
        assertTrue(OrpheonManifest.parse(manifest(2, "1.1.0", more = ",{\"name\":\"library.read\"}"))!!.asksMoreThan(now))
    }

    @Test
    fun `addresses of repositories`() {
        fun page(address: String) = ExtensionRepository.of(address)?.page
        assertEquals("https://github.com/o/r", page("github.com/o/r.git"))
        assertEquals("https://github.com/o/r", page("https://www.github.com/o/r/tree/main?x=1"))
        assertEquals("https://gitlab.com/a/b/c", page("https://gitlab.com/a/b/c/-/tree/main"))
        assertEquals("https://codeberg.org/o/r", page("https://codeberg.org/o/r 12/3"))
        assertNull(page("https://github.com/o/r/releases/download/v1/x.zip"))
        assertNull(page("https://github.com/o/.."))
        assertNull(page("https://example.com/github.com/o/r"))
    }

    @Test
    fun `Discover shows what is not installed`() {
        val base = PREVIEW_CATALOG.first()
        val state = ExtensionsState(
            installed = listOf(base.copy(id = "own", phase = ExtensionPhase.Installed), base.copy(id = "new", phase = ExtensionPhase.Installed)),
            discover = listOf("free", "own", "new").map { id ->
                base.copy(id = id, phase = if (id == "free") ExtensionPhase.NotInstalled(true) else ExtensionPhase.Installed)
            },
            found = listOf(base.copy(id = "other", phase = ExtensionPhase.NotInstalled(true))),
        )
        assertEquals(listOf("free", "new", "other"), toDiscover(storeListings(state), tapped = setOf("new")).map { it.id })
    }

    private fun nothingNamed() {
        for (words in listOf("orpheon", "myspoti+NOT+myspotify", "revera+extension", "spotishit+extension")) web[named(words)] = """{"items":[]}"""
        for (words in listOf("myspoti+NOT+myspotify", "orpheon+extension")) web[named(words, "readme")] = """{"items":[]}"""
    }

    private fun repo(path: String, id: Int, stars: Int) =
        """{"full_name":"$path","id":$id,"owner":{"id":${id * 10}},"pushed_at":"${today}T10:00:00Z","stargazers_count":$stars}"""

    private fun manifest(code: Int, version: String, id: String = ID, hosts: String = "\"a.example\"", more: String = "") =
        """{"id":"$id","name":"Sample","version":"$version","versionCode":$code,"main":"main.js","actions":[{"name":"network","hosts":[$hosts]}$more]}"""

    private fun install(source: String): OrpheonPackage {
        val zip = File(app.cacheDir, "found-test.zip")
        zip(zip, manifest(1, "1.0.0"))
        return packages.installZip(zip, source).getOrThrow()
    }

    private fun zip(file: File, manifest: String) = ZipOutputStream(file.outputStream()).use { out ->
        for ((name, text) in listOf("manifest.json" to manifest, "main.js" to "//")) {
            out.putNextEntry(ZipEntry(name))
            out.write(text.toByteArray())
            out.closeEntry()
        }
    }

    private companion object {
        fun named(words: String, place: String = "name,description,topics") =
            "https://api.github.com/search/repositories?q=$words+in:$place+fork:true+archived:false&sort=updated&order=desc&per_page=100"

        const val ID = "org.example.a"
        const val DOWN = "down"
        const val GITHUB = "https://api.github.com/search/repositories?q=topic:myspoti-extension+fork:true+archived:false&sort=updated&order=desc&per_page=100"
        const val GITLAB = "https://gitlab.com/api/v4/projects?topic=myspoti-extension&visibility=public&archived=false&order_by=last_activity_at&sort=desc&per_page=100"
        const val CODEBERG = "https://codeberg.org/api/v1/repos/search?q=myspoti-extension&topic=true&archived=false&sort=updated&order=desc&limit=50"
        const val BLOCKED = "https://raw.githubusercontent.com/kota-zo/myspoti-extensions/main/blocked.json"
    }
}
