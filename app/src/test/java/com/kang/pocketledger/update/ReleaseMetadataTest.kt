package com.kang.pocketledger.update
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import org.json.JSONArray

class ReleaseMetadataTest {
    private fun release(tag:String="v1.3.2", url:String?=null, digest:String="sha256:"+"a".repeat(64), size:Long=2900000, prerelease:Boolean=false):String {
        val asset=JSONObject().put("name","PocketLedger-$tag.apk").put("state","uploaded")
            .put("size",size).put("digest",digest)
            .put("browser_download_url",url ?: "https://github.com/Chinalelle/PocketLedger/releases/download/$tag/PocketLedger-$tag.apk")
        return JSONObject().put("tag_name",tag).put("draft",false).put("prerelease",prerelease)
            .put("assets",JSONArray().put(asset)).toString()
    }
    @Test fun stableVersionComparison() {
        assertTrue(ReleaseMetadata.isNewer("1.10.0","1.9.9"))
        assertFalse(ReleaseMetadata.isNewer("1.3.1","1.3.1"))
        assertFalse(ReleaseMetadata.isNewer("1.2.99","1.3.1"))
        assertFalse(ReleaseMetadata.isNewer("2.0.0-beta","1.3.1"))
    }
    @Test fun acceptsOnlyOfficialStableNewRelease() {
        assertEquals("1.3.2",ReleaseMetadata.parse(release(),"1.3.1")?.version)
        assertNull(ReleaseMetadata.parse(release("v1.3.1"),"1.3.1"))
        assertNull(ReleaseMetadata.parse(release(prerelease=true),"1.3.1"))
    }
    @Test fun rejectsTamperedMetadata() {
        listOf(release(url="https://example.com/x.apk"), release(digest="sha256:bad"),release(size=Long.MAX_VALUE)).forEach {
            assertTrue(runCatching { ReleaseMetadata.parse(it,"1.3.1") }.isFailure)
        }
    }
}
