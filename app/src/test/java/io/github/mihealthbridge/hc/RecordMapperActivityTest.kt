package io.github.mihealthbridge.hc

import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.StepsRecord
import io.github.mihealthbridge.mi.MiItem
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordMapperActivityTest {
    // 2026-12-15 10:00 (+08:00)
    private val t0 = 1_797_300_000L
    private val mapper = RecordMapper(nowMillis = (t0 + 86_400) * 1000)

    private fun step(sid: String, t: Long, steps: Long) = MiItem(
        time = t, zoneOffsetSec = 28_800, sid = sid, key = "steps", category = null,
        value = JSONObject().put("time", t).put("steps", steps).put("distance", steps * 0.6).put("calories", 0),
    )
    private fun kcal(sid: String, t: Long, k: Double) = MiItem(
        time = t, zoneOffsetSec = 28_800, sid = sid, key = "calories", category = null,
        value = JSONObject().put("time", t).put("calories", k),
    )

    /** 真实情况：同一段步行手环和手机各记一份，不能相加。 */
    @Test fun overlappingPhoneStepsAreNotDoubleCounted() {
        val band = listOf(step("872537235", t0, 100), step("872537235", t0 + 60, 120))
        val phone = listOf(
            step("hlth.gen_1", t0 + 10, 90),      // 与手环同一分钟 → 丢弃
            step("hlth.gen_1", t0 + 65, 110),     // 与手环同一分钟 → 丢弃
            step("hlth.gen_1", t0 + 3_600, 300),  // 手环没记录的时段（如没戴手环）→ 保留
        )
        val steps = mapper.dailyActivity(band + phone, emptyList()).filterIsInstance<StepsRecord>().single()
        assertEquals(100L + 120 + 300, steps.count)
    }

    @Test fun overlappingPhoneCaloriesAreNotDoubleCounted() {
        val items = listOf(kcal("872537235", t0, 5.0), kcal("hlth.gen_1", t0 + 20, 4.0), kcal("hlth.gen_1", t0 + 600, 2.0))
        val k = mapper.dailyActivity(listOf(step("872537235", t0, 10)), items).filterIsInstance<ActiveCaloriesBurnedRecord>().single()
        assertEquals(7.0, k.energy.inKilocalories, 1e-9)
    }

    @Test fun onlyGeneratedDataIsKept() {
        val steps = mapper.dailyActivity(listOf(step("hlth.gen_1", t0, 50), step("hlth.gen_1", t0 + 60, 70)), emptyList())
            .filterIsInstance<StepsRecord>().single()
        assertEquals(120L, steps.count)
    }
}
