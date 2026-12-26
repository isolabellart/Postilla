package com.darkwisp.app.ui.component

import java.io.File
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test

/** Source contract for the artwork approved at c516eba4. Device comparison is separate. */
class Studio01IntegrityTest {
    private val src = listOf(File("src/main"), File("app/src/main")).first { it.resolve("res/drawable").isDirectory }
    private val drawables = src.resolve("res/drawable")
    private fun digest(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun exactApprovedPathsAndOpticalSizes() {
        val expected = mapOf(
            "studio01_i001" to "98703cddcf7df60ad144529a6eb13f3389e4941ab1d64945c1f40df161d1eed7",
            "studio01_i002" to "01365f51ce5521305f26e4633ca707c042f086d5de9ef1c54f70fbb68bac4453",
            "studio01_i003" to "bb3d2f730113160451d56a8102934cb3979bb1ed878d8a723eaca5a21088aa6b",
            "studio01_i004" to "36cb2b1454a9aba78f37b6c0d23ccba7b3dd60134bc6386dab3ebc648b244088",
            "studio01_i005" to "92055d9fe2c50b4f6e899fb64c302b8645ac11cfcd4268e80c38d28a51be46c9",
            "studio01_i006" to "93c83f9a5daa7eea63ca0ea9c68f9ad5e19e8bc85d9efc99e7fb09e9a2deee4d",
            "studio01_i008" to "a96d9cc4a5f1d93e9edf80524eb562c8bff74b3767829db3dacc9cb60039d8c4",
            "studio01_i009" to "c078cd186e4b78fff8aa8db7dd882e0985e48f9a92d348449319ae91649ddf71",
            "studio01_i010" to "ed72485765bfdce356a8581f340faaae6978ae458639ae41e1d1e34ca0d6a0e1",
            "studio01_i011" to "d088f4969077998604f6ea327b0d118294b88e7a327f17dcfd19fecb1dc56831",
            "studio01_i012" to "e90dffba07d8ba3088d8ac0a139227ba2799500cb3f1ce6dab4132461649ab63",
            "studio01_i013" to "e3d0c98fd16b71d9689f2410dbabf5c05c6c80f997140108466f71d2de01b44f",
            "studio01_i014" to "3c2711b1882ed3c8dd82d167ab00b5ea9d218cd64647f8aca57eec76c74b545d",
            "studio01_i015" to "e33fa2ba512260b9d703b4ec4bb421acef0dec4bbfcd7dbfd892b3d2406d6d4b",
            "studio01_i016" to "8e3d377aee852c0d6350b2471ffaea46f34e6dc52184e1623941f114b8d6ca35",
            "studio01_i017" to "90429fa28b1dcda5d994581220971350ed70b0ed8f657046612f2ac4d451031a",
            "studio01_i018" to "47301afe39b440a6d368da4ffa3361a57a1163cf0b18a18920e372daec7c9d2e",
            "studio01_i019" to "a742a97f184361fffedad8bb467a16bce6da1e3f31046a0ec65d971b7aef06ea",
            "studio01_i020" to "2924b94e556fdf56b58125f491a498b879c3232340c31eb98b4b4e780f93e52e",
            "studio01_i021" to "c198a379cbd96cc416f9991044c848cdfb93518e5720e09f911b2fb320553b34",
            "studio01_i022" to "91b0c8f5907defb107512a973c4c91ae9e45c248079e2893530b589b960cba24",
            "studio01_i023" to "d2d4eca3837fc59e1865a1b4fea4fc68e65ba7d2bb7b701b91085bff01bca0ec",
            "studio01_i024" to "3ec902dc8e23dd9cfd9b87908fd7c476a199a330338acf39454134a5f394b088",
            "studio01_i025" to "10d327bc1b7f687cfabae8a4a86143e4db5d4dc5c5877115795d93c94a689ed2",
            "studio01_i026" to "de61310c101a350a85c9417931c22a71be7b99cc38cbe8a9f890e94874257395",
            "studio01_i028" to "a3b534f638cf24e33de9bc7084546f561cea6f9532fefc10ec1f8dcaeca28b8e",
            "studio01_i029" to "479381b5f2b017f7c3713328b5b48d300865e44cbc9668468a912ae7d2e17120",
            "studio01_i030" to "c7fc79de97a9458b103bbe86c095d0e56217bffc227472e5377122875104df7f",
            "studio01_i032" to "15b141949ddc6c76b490d9a686c8e5ff8781dc5f8fb87bb031d6e188177ce2f4",
            "studio01_i033" to "cb669a035bb5289901e97e645d2066bd585d1cf44481fa67b532afac336fdcb5",
            "studio01_i034" to "f1375752d2b3f5e579bc06056ac4c05dfc2aa62eccc51c0df224bdbb8ef29b20",
            "studio01_i035" to "01365f51ce5521305f26e4633ca707c042f086d5de9ef1c54f70fbb68bac4453",
            "studio01_i036" to "f18f71aa5f3b96fe0159cc57a6f3bf3ffab6b0617c0839102e74a35f49f85219",
            "studio01_i037" to "6f576961f0777a190965c392982007d58f4a97a67dd5353211c2f039741cc6b1",
            "studio01_i038" to "454433a687d6c7eedf71ecf73753cccd7998d8a6cada856609d228406f42c8e7",
            "studio01_i039" to "8e874d7ccdee4a153aa7002bf1f90c4c85bb81a58284daba466eab4eea52cf93",
            "studio01_i040" to "2a36fda6097478762dbb379e913027772020c60b0dc44c2963dc8c90a85a6c8b",
            "studio01_i041" to "d088f4969077998604f6ea327b0d118294b88e7a327f17dcfd19fecb1dc56831",
            "studio01_i042" to "319f0e6776ad59811407d07054f1dcfc3369540d79dd83bd9a1f749e1808fc5c",
            "studio01_i043" to "f138d9032764dccd340f4dd34d9cef0a8cf8de2f4d1f661d9a7560409a7c82cd",
            "studio01_i044" to "923502605a57a8f7d81c0fc22411bc5337736ec14db53b2a12445e795e6e1807",
            "studio01_i045" to "07752642b19e5bb66a3d2e1feeeb8998c550a634dd8c658c22b74615751a54a5",
            "studio01_i046" to "e4f59374396aa5edd93f3069f834f3143d7087177083303ed32bdc78635678e5",
            "studio01_i047" to "91db5b0da8a0697c1cf619c07537a80b631c944d8c363273fbbf591533dbad88",
            "studio01_i048" to "77d2ee3ec9b33c7087c6687c5b7d4286f6a46ecf22ccfd6814f0df6b63b1f8d3",
            "studio01_i049" to "c7fc79de97a9458b103bbe86c095d0e56217bffc227472e5377122875104df7f",
            "studio01_i050" to "b19df8f2d5406fc6a26f4959fc8dbc2f5655c65536844eb090e36d114634ce4c",
            "studio01_i051" to "b5af0bf16dd404b16769df5a7678b9d77f58cee1ad80bc87b2312619cdb111ae",
            "studio01_i052" to "82276223ca488ea08aa292a474439ddceb9d83b3039a83ad990e47567ba4ba82",
            "studio01_i053" to "85f82669b4ce049a93b84664f819e8d4e9d687f770f64536a5229098302a5e7c",
            "studio01_i054" to "c3bc96418c401fc76697e20909bf1a9810d383075fefcfc7899da01d6b20d0a3",
            "studio01_i055" to "759fc3a583be868892f9764be47d054c566655ed1695bb5b2133d7bfacbf73b1",
            "studio01_i056" to "d0da6f63d769c4a3c79515aee5c698bee569662b7b1c56a3be189a7ca716f01f",
            "studio01_i057" to "4f05c999104e957640134752ae1e77db03b84f8d6f097003b8cec90b3e656ee1",
            "studio01_i058" to "4d3630c29d7c2a0e10ee7911b03c6303ac2631c52b3eb3e07ed27f513aee82c4",
            "studio01_i059" to "c198a379cbd96cc416f9991044c848cdfb93518e5720e09f911b2fb320553b34",
            "studio01_i060" to "91b0c8f5907defb107512a973c4c91ae9e45c248079e2893530b589b960cba24",
            "studio01_i061" to "560a2b371defe5672a01ee143ddc4573c22d25fbe82e39babc3627e6fd486896",
            "studio01_i062" to "7604821c941fcd94e985e5fabf3b833030c077c9a8a4b4ef5cb5a2a3a3297c35",
            "studio01_i063" to "fb4aca79caaee6a3bc2f3422414dea70319524fa879fb0daa4587a7f5abdad33",
            "studio01_i064" to "b67284c28338c9798784ee274e436d848378aba6907443267391cc8ba963de46",
            "studio01_i065" to "22ff8565b7a943b44da4706321fea3f1396f37278c94da0ea4d0c17d4f69f455",
            "studio01_i066" to "4e3e0d78183a7e512abc4a5693cf5621ed0814740683672e33817b84abcb62c6",
            "studio01_i067" to "cb669a035bb5289901e97e645d2066bd585d1cf44481fa67b532afac336fdcb5",
            "studio01_i068" to "3ed4d4aeed1f86715eb99e41e614cd608546a134e6277678a87dd4a0741e6f86",
            "studio01_i069" to "01365f51ce5521305f26e4633ca707c042f086d5de9ef1c54f70fbb68bac4453",
            "studio01_i070" to "8e874d7ccdee4a153aa7002bf1f90c4c85bb81a58284daba466eab4eea52cf93",
            "studio01_i071" to "d0da6f63d769c4a3c79515aee5c698bee569662b7b1c56a3be189a7ca716f01f",
            "studio01_i072" to "759fc3a583be868892f9764be47d054c566655ed1695bb5b2133d7bfacbf73b1",
            "studio01_i073" to "fb4aca79caaee6a3bc2f3422414dea70319524fa879fb0daa4587a7f5abdad33",
            "studio01_i074" to "8cbb8991109185f8f146c77a62a3e532411530989d236d2f174632604bca91a3",
            "studio01_i075" to "e7403f6aa457bae751cd5ee1a81d5da263881b155f5342669eefae882f85a740",
            "studio01_i076" to "c4fe85462373199d1f420cc49990f928259762959ad144eb9a17054c2c4ac59a",
            "studio01_i077" to "0efc13ea6d619c458c0d7ab4c2792c6dfe30cc5081dc9eac5a88ea04fc800b0f",
            "studio01_i078" to "f138d9032764dccd340f4dd34d9cef0a8cf8de2f4d1f661d9a7560409a7c82cd",
            "studio01_i079" to "4f05c999104e957640134752ae1e77db03b84f8d6f097003b8cec90b3e656ee1",
            "studio01_i080" to "dd79616db004a5002decd58bedf386044e63503ce2ab6bada5b4b8253f71722d",
            "studio01_i081" to "2ddd4f65617ef0a2d7408866a138f82f4b4978761d3b9dd34a78eebf3027425c",
            "studio01_i082" to "3ec902dc8e23dd9cfd9b87908fd7c476a199a330338acf39454134a5f394b088",
            "studio01_i083" to "ebe260b83ea6ce347eb5af88ab31dc4f0dc7b046a9fe177b3c14f35c652c7bab",
            "studio01_i084" to "31aff28b1f7a04eb51d4a10148d9765dd564707784e2a9f1eaea199815aa5156",
            "studio01_i085" to "3ed4d4aeed1f86715eb99e41e614cd608546a134e6277678a87dd4a0741e6f86",
            "studio01_i086" to "f4c270beb881f9dbca9ec1455fb755b205f5c40d0d081711620dec21ab3313ba",
            "studio01_i087" to "14914a4a27b07e510ee6d63b888e39962727c0351b5a00a511849e2fe8a343fb",
            "studio01_i088" to "ce8db37691a1cd6f865b3885266e7cec541a2db915c4d15ac4b0915f383a5365",
            "studio01_i089" to "eb139758ccf5fa56c992516f8c2b2b0988204d82fb29a9f7a4a1f89efd019cb9",
            "studio01_i090" to "dd79616db004a5002decd58bedf386044e63503ce2ab6bada5b4b8253f71722d",
            "studio01_i091" to "923502605a57a8f7d81c0fc22411bc5337736ec14db53b2a12445e795e6e1807",
            "studio01_i092" to "f097e83d58446d8f689c08d451ce8c57b40bcadbf3b6851f133d968b7cd97382",
            "studio01_i093" to "7be11f70b6acf732888c3cc72600ee87e411a3a7a8de494a5048d92e0961a05a",
            "studio01_i094" to "3c2711b1882ed3c8dd82d167ab00b5ea9d218cd64647f8aca57eec76c74b545d",
            "studio01_i095" to "3c76998ea844cbf3e04520feae2f0db12674b1b6007dc1905d5e78d14291611f",
            "studio01_i096" to "8cdf89b836cee7f959d3acda3c5ee7f120d92e7727b6502267489b18ca2f58eb",
            "studio01_i097" to "d6cf7f58876875031d22c98aaae975d80e141baffac9e3c76bb4e6d8a76a846c",
            "studio01_i098" to "48289ccb15cdf782102fbf04f795f0ad040aa2dc7af34553d08c135bb0f68822",
            "studio01_i099" to "94bec7c5011108f5cfddf78d997b4d382056f62be81df218669f58883a50cb27",
            "studio01_i100" to "570f7617f1c5d9342d6c584d8408af626c7544e3eb0400f2224fe0e23be1c28b",
            "studio01_i101" to "8a6990b9c59c8ca1d8d1aed503bf9f493eef24d3b0bc20e39207c92041f186ac",
            "studio01_i102" to "059a3aa1a4c73e3633f4c7c4a384d7ad05f7fca01a7f2e2131071e19996c45b2",
            "studio01_i103" to "ca9e701f636d2143ab64da15e8e5ce15b2443305ab419049449762d1e7aca5e8",
            "studio01_i104" to "32953e29b9a8cbefb688d2b772f152859ed851ac69e5439c7d5c072314047a09",
        )
        assertEquals(101, expected.size)
        assertEquals(expected.keys, drawables.listFiles()!!.filter { it.name.startsWith("studio01_") }.map { it.nameWithoutExtension }.toSet())
        val builder = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        expected.forEach { (name, hash) ->
            val vector = builder.parse(drawables.resolve("$name.xml")).documentElement
            for (dim in listOf("Width", "Height")) {
                assertEquals(name, "24dp", vector.getAttribute("android:" + dim.lowercase()))
                assertEquals(name, "24", vector.getAttribute("android:viewport$dim"))
            }
            val paths = vector.getElementsByTagName("path")
            assertEquals(name, 1, paths.length)
            val path = paths.item(0) as org.w3c.dom.Element
            assertEquals(name, "1.5", path.getAttribute("android:strokeWidth"))
            assertEquals(name, "round", path.getAttribute("android:strokeLineCap"))
            assertEquals(name, "round", path.getAttribute("android:strokeLineJoin"))
            assertEquals(name, hash, digest(path.getAttribute("android:pathData").toByteArray()))
        }
    }

    @Test fun keepConnectedRelayAssetAndBinding() {
        val relay = drawables.resolve("forma_relays.xml").readBytes()
        assertEquals("66e3886de99d65147c4468100cbf4868c3d5f46912439627ecf937e1e3a9d778", digest(relay))
        val ui = src.resolve("kotlin/com/darkwisp/app/ui")
        assertTrue(ui.resolve("component/FormaIcon.kt").readText().contains("\"Hub\" -> R.drawable.forma_relays"))
        assertTrue(ui.resolve("screen/FeedScreen.kt").readText().contains("Icon(Icons.Outlined.Hub,"))
    }
}
