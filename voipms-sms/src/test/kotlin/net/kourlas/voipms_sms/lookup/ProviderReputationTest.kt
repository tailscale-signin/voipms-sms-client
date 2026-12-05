package net.kourlas.voipms_sms.lookup

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProviderReputationTest {
    private val number = "+14165550199"

    private fun response() = JSONObject().put("success", true).put("valid", true)
        .put("formatted", number).put("line_type", "VOIP").put("name", "Example business")

    @Test fun explicitSpamReportsRemainVisibleAlongsideANameAndLowFraudScore() {
        val facts = ProviderLookup.parse(CallerSource.IPQS, number, response()
            .put("fraud_score", 0).put("spammer", true))
        assertTrue(facts.any { it.kind == FactKind.REPORTS })
        assertTrue(CallerFact(FactKind.NAME, "Example business") in facts)
        assertTrue(CallerFact(FactKind.RISK, "0/100") in facts)
    }

    @Test fun voipHighRiskAndRecentAbuseAreNotSubstitutesForAnExplicitSpamReport() {
        for (flag in listOf(false, JSONObject.NULL, "true", 1)) {
            val facts = ProviderLookup.parse(CallerSource.IPQS, number, response()
                .put("fraud_score", 100).put("recent_abuse", true).put("VOIP", true).put("spammer", flag))
            assertFalse(facts.any { it.kind == FactKind.REPORTS })
            assertTrue(CallerFact(FactKind.RISK, "100/100") in facts)
        }
        assertFalse(ProviderLookup.parse(CallerSource.IPQS, number, response()).any { it.kind == FactKind.REPORTS })
    }

    @Test fun spamFromADifferentOrInvalidNumberCannotBecomeASenderWarning() {
        assertThrows(IllegalArgumentException::class.java) {
            ProviderLookup.parse(CallerSource.IPQS, number, response()
                .put("formatted", "+12025550123").put("spammer", true))
        }
        assertTrue(ProviderLookup.parse(CallerSource.IPQS, number, response()
            .put("valid", false).put("spammer", true)).isEmpty())
    }
}
