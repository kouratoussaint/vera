package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.support.GoogleAuth
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.feature.obd.DtcCatalog
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/**
 * Vera Mobile 0.4.1 : `core:sync` et l'appli sont compilés avec un JDK récent, mais tournent sur des
 * téléphones dès Android 8 (minSdk 26). Un appel Java plus récent passe les essais et plante sur le
 * téléphone : c'est arrivé avec `URLEncoder.encode(String, Charset)` (API 33) dans `PairingCode.parse`.
 * Ce test lit le code compilé (l'appli, `core:sync`, `core:support` et `feature:obd`) et vérifie
 * chaque appel aux classes `java.*` et `javax.*` dans la liste des API d'Android (`api-versions.xml`
 * du SDK).
 */
class AndroidApiTest {
    @Test
    fun `aucun appel Java plus recent qu'Android 8 dans le code du telephone`() {
        val api = ApiVersions.find()
        assumeTrue("SDK Android introuvable (ANDROID_HOME ou local.properties)", api != null)
        val roots = listOf(
            MainActivity::class.java,
            SyncProtocol::class.java,
            DtcCatalog::class.java,
            GoogleAuth::class.java,
        ).map {
            File(it.protectionDomain.codeSource.location.toURI())
        }
        val found = roots.flatMap(::classes).flatMap { (name, bytes) ->
            references(bytes).mapNotNull { ref ->
                api!!.since(ref).takeIf { it > MIN_SDK }?.let { "$name → $ref (API $it)" }
            }
        }.distinct().sorted()
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `le test reconnait l'appel qui plantait`() {
        val api = ApiVersions.find()
        assumeTrue(api != null)
        val bad = Ref("java/net/URLEncoder", "encode(Ljava/lang/String;Ljava/nio/charset/Charset;)Ljava/lang/String;")
        assertEquals(33, api!!.since(bad))
        assertEquals(
            1,
            api.since(Ref("java/net/URLEncoder", "encode(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;")),
        )
    }

    /** Une méthode (`nom(signature)`) ou un champ (`nom`) d'une classe. */
    data class Ref(val owner: String, val member: String) {
        override fun toString() = "${owner.replace('/', '.')}.$member"
    }

    private fun classes(root: File): List<Pair<String, ByteArray>> = if (root.isDirectory) {
        root.walkTopDown().filter { it.extension == "class" }.map { it.name to it.readBytes() }.toList()
    } else {
        ZipFile(root).use { zip ->
            zip.entries().toList().filter { it.name.endsWith(".class") }.map {
                it.name to
                    zip.getInputStream(it).readBytes()
            }
        }
    }

    private fun references(bytes: ByteArray): Set<Ref> {
        val refs = HashSet<Ref>()
        val method = object : MethodVisitor(Opcodes.ASM9) {
            override fun visitMethodInsn(opcode: Int, owner: String, name: String, desc: String, itf: Boolean) {
                if (platform(owner)) refs += Ref(owner, name + desc)
            }

            override fun visitFieldInsn(opcode: Int, owner: String, name: String, desc: String) {
                if (platform(owner)) refs += Ref(owner, name)
            }
        }
        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(a: Int, n: String?, d: String?, s: String?, e: Array<out String>?) = method
            },
            ClassReader.SKIP_DEBUG,
        )
        return refs
    }

    private fun platform(owner: String) = owner.startsWith("java/") || owner.startsWith("javax/")

    /** Liste des API d'Android : depuis quelle version chaque classe, méthode et champ existe. */
    private class ApiVersions(private val classes: Map<String, Entry>) {
        class Entry(val since: Int, val parents: List<String>, val members: Map<String, Int?>)

        /** Version d'Android où [ref] apparaît ; [ABSENT] si la classe n'existe pas sur Android. */
        fun since(ref: Ref): Int {
            val entry = classes[ref.owner] ?: return ABSENT
            return member(ref.owner, ref.member, HashSet())?.let { maxOf(it, entry.since) } ?: entry.since
        }

        private fun member(owner: String, member: String, seen: MutableSet<String>): Int? {
            val entry = classes[owner]?.takeIf { seen.add(owner) }
            return when {
                entry == null -> null
                entry.members.containsKey(member) -> entry.members[member] ?: entry.since
                else -> entry.parents.firstNotNullOfOrNull { member(it, member, seen) }
            }
        }

        companion object {
            fun find(): ApiVersions? = listOfNotNull(
                System.getenv("ANDROID_HOME"),
                System.getenv("ANDROID_SDK_ROOT"),
                localSdk(),
            ).map { File(it, "platforms") }.filter { it.isDirectory }
                .flatMap { it.listFiles().orEmpty().toList() }
                .map { File(it, "data/api-versions.xml") }.filter { it.isFile }
                .maxByOrNull { it.parentFile.parentFile.name.substringAfter('-').toIntOrNull() ?: 0 }
                ?.let(::parse)

            private fun localSdk(): String? = File("../local.properties").takeIf { it.isFile }?.readLines()
                ?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter('=')

            private fun parse(file: File): ApiVersions {
                val classes = HashMap<String, Entry>()
                var name: String? = null
                var since = 1
                var parents = ArrayList<String>()
                var members = HashMap<String, Int?>()
                val handler = object : DefaultHandler() {
                    override fun startElement(uri: String?, local: String?, q: String, attrs: Attributes) {
                        when (q) {
                            "class" -> {
                                name = attrs.getValue("name")
                                since = attrs.getValue("since")?.toInt() ?: 1
                                parents = ArrayList()
                                members = HashMap()
                            }
                            "extends", "implements" -> parents += attrs.getValue("name")
                            "method", "field" -> members[attrs.getValue("name")] = attrs.getValue("since")?.toInt()
                        }
                    }

                    override fun endElement(uri: String?, local: String?, q: String) {
                        if (q == "class") name?.let { classes[it] = Entry(since, parents, members) }
                    }
                }
                SAXParserFactory.newInstance().newSAXParser().parse(file, handler)
                return ApiVersions(classes)
            }
        }
    }

    private companion object {
        const val MIN_SDK = 26
        const val ABSENT = 999
    }
}
