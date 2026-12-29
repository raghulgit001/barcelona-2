package com.barcelonafc.v2

import com.barcelonafc.v2.data.DemoPhase
import com.barcelonafc.v2.data.FixtureItem
import com.barcelonafc.v2.data.MatchStateMachine
import com.barcelonafc.v2.data.WidgetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchStateMachineTest {

    private val espKo = MatchStateMachine.parseUtcIso("2027-01-02T20:00:00Z")!!
    private val osaKo = MatchStateMachine.parseUtcIso("2027-01-10T20:00:00Z")!!

    private fun sampleFixtures() = listOf(
        FixtureItem(
            id = "esp-bar", month = "January 2027", status = "NS", comp = "La Liga",
            round = "MD18", dateIST = "Sun, 03 Jan 2027", timeIST = "01:30 AM IST", timeTbc = false,
            home = "Espanyol", away = "FC Barcelona", hs = null, `as` = null, res = null,
            venue = "RCDE Stadium", scorers = null, kickoffMillis = espKo, finishedAtMillis = null,
            detailId = "esp-bar"
        ),
        FixtureItem(
            id = "osa-bar", month = "January 2027", status = "NS", comp = "La Liga",
            round = "MD19", dateIST = "Sun, 10 Jan 2027", timeIST = "Time TBC", timeTbc = true,
            home = "Osasuna", away = "FC Barcelona", hs = null, `as` = null, res = null,
            venue = "El Sadar", scorers = null, kickoffMillis = osaKo, finishedAtMillis = null,
            detailId = "esp-bar"
        )
    )

    @Test
    fun preMatchShowsCountdown() {
        val state = MatchStateMachine.resolveWidgetState(sampleFixtures(), espKo - 3_600_000L)
        assertNotNull(state)
        assertEquals(WidgetMode.COUNTDOWN, state!!.mode)
        assertEquals("esp-bar", state.fixture.id)
    }

    @Test
    fun extraTimeHoldsResult24hFromActualFinish() {
        // Copa/UCL knockout finishes 2h50m after kickoff (not hardcoded 2h)
        val actualFinish = espKo + 170L * 60_000L
        val fixtures = listOf(
            sampleFixtures()[0].copy(status = "AET", hs = 1, `as` = 2, finishedAtMillis = actualFinish),
            sampleFixtures()[1]
        )

        // 23h59m after actual finish -> STILL in result hold!
        val holdState = MatchStateMachine.resolveWidgetState(fixtures, actualFinish + 23L * 3_600_000L + 59L * 60_000L)
        assertEquals(WidgetMode.RESULT_HOLD, holdState!!.mode)
        assertEquals("esp-bar", holdState.fixture.id)
        assertTrue(holdState.statusText.contains("WIN"))

        // 24h01m after actual finish -> Advances to Osasuna!
        val nextState = MatchStateMachine.resolveWidgetState(fixtures, actualFinish + 24L * 3_600_000L + 60_000L)
        assertEquals(WidgetMode.COUNTDOWN, nextState!!.mode)
        assertEquals("osa-bar", nextState.fixture.id)
    }

    @Test
    fun postponedMatchIsSkipped() {
        val fixtures = listOf(
            sampleFixtures()[0].copy(status = "POSTP"),
            sampleFixtures()[1]
        )
        val state = MatchStateMachine.resolveWidgetState(fixtures, espKo - 60_000L)
        assertEquals("osa-bar", state!!.fixture.id)
    }

    @Test
    fun istMidnightConversionIsCorrect() {
        val formatted = MatchStateMachine.formatIstKickoff(espKo, false)
        assertTrue("Expected Sun, 03 Jan and 1:30 in '$formatted'", formatted.contains("03 Jan") && formatted.contains("1:30"))
    }

    @Test
    fun demoOverridesWork() {
        val live = MatchStateMachine.resolveWidgetState(sampleFixtures(), espKo - 10_000L, DemoPhase.LIVE)
        assertEquals(WidgetMode.LIVE, live!!.mode)
        assertTrue(live.isDemo)
        val after = MatchStateMachine.resolveWidgetState(sampleFixtures(), espKo - 10_000L, DemoPhase.AFTER)
        assertEquals("osa-bar", after!!.fixture.id)
    }

    @Test
    fun uclWidgetTextSwitchesAfterLeaguePhase() {
        val base = com.barcelonafc.v2.data.BarcelonaFeed(
            version = "2026-12-28", season = "2026–27", coach = "Hansi Flick", streakText = "12 Wins",
            laLigaPos = 1, laLigaPts = 51, laLigaGap = "+8", laLigaForm = listOf("W", "W", "W"),
            uclPos = 2, uclPts = 15, uclPhase = "LEAGUE", uclStatusText = "",
            broadcastIndia = emptyMap(), availability = emptyList(), matches = emptyMap(),
            fixtures = emptyList(), laLigaTable = emptyList(), uclTable = emptyList(),
            squad = emptyList(), leaders = emptyList(), yearStats = emptyList()
        )
        assertEquals("#2 · 15 pts", base.uclWidgetText)
        assertEquals("R16", base.copy(uclPhase = "R16").uclWidgetText)
        assertEquals("QF vs PSG", base.copy(uclPhase = "QF", uclStatusText = "QF vs PSG").uclWidgetText)
    }

    @Test
    fun exitedCompetitionHidesAfter24Hours() {
        val exitStr = "2026-09-16T20:58:00Z"
        val exitMs = MatchStateMachine.parseUtcIso(exitStr)!!
        val base = com.barcelonafc.v2.data.BarcelonaFeed(
            version = "2026-12-29", season = "2026–27", coach = "Hansi Flick", streakText = "17W 0D 1L",
            laLigaPos = 1, laLigaPts = 51, laLigaGap = "+8", laLigaForm = listOf("W", "W", "W"),
            uclPos = 2, uclPts = 15, copaExitedAtUtc = exitStr,
            broadcastIndia = emptyMap(), availability = emptyList(), matches = emptyMap(),
            fixtures = emptyList(), laLigaTable = emptyList(), uclTable = emptyList(),
            squad = emptyList(), leaders = emptyList(), yearStats = emptyList()
        )
        assertTrue(base.isCompVisibleInWidget(exitStr, exitMs + 23L * 3_600_000L))
        assertTrue(!base.isCompVisibleInWidget(exitStr, exitMs + 24L * 3_600_000L + 1000L))
        assertTrue(base.activeWidgetCups(exitMs + 25L * 3_600_000L).none { it.label == "COPA" })
    }

    @Test
    fun tier1BreakingWindowWorks() {
        val now = MatchStateMachine.parseUtcIso("2026-12-29T06:00:00Z")!!
        val freshT1 = com.barcelonafc.v2.data.NewsTickerItem(
            id = "n1", tag = "TRANSFER", headline = "Deal agreed", source = "Test",
            url = "https://example.com", journalist = "Fabrizio Romano", tier = 1,
            publishedAtUtc = "2026-12-28T18:00:00Z"
        )
        val oldT1 = freshT1.copy(id = "n2", publishedAtUtc = "2026-12-25T00:00:00Z")
        val freshT2 = freshT1.copy(id = "n3", tier = 2)
        assertTrue(freshT1.isFreshBreaking(now))
        assertTrue(!oldT1.isFreshBreaking(now))
        assertTrue(!freshT2.isFreshBreaking(now))
        assertEquals("TIER 1 · ROMANO", freshT1.badgeLabel)
    }

    @Test
    fun transferWindowTransitionsCleanly() {
        val ws = com.barcelonafc.v2.data.TransferWindowManager.DEFAULT_WINDOWS
        val openMs = ws[0].opensAtMillis
        val closeMs = ws[0].closesAtMillis

        // 150h before open -> HIDDEN (not shown on widgets)
        val hidden = com.barcelonafc.v2.data.TransferWindowManager.resolve(ws, openMs - 150L * 3_600_000L)
        assertEquals(com.barcelonafc.v2.data.TransferWindowPhase.HIDDEN, hidden.phase)
        assertTrue(!hidden.showOnWidget)

        // 88h before open -> OPENS_SOON
        val soon = com.barcelonafc.v2.data.TransferWindowManager.resolve(ws, openMs - 88L * 3_600_000L)
        assertEquals(com.barcelonafc.v2.data.TransferWindowPhase.OPENS_SOON, soon.phase)
        assertTrue(soon.showOnWidget)
        assertTrue(!soon.isOpen)

        // Mid-window -> OPEN
        val open = com.barcelonafc.v2.data.TransferWindowManager.resolve(ws, openMs + 10L * 24L * 3_600_000L)
        assertEquals(com.barcelonafc.v2.data.TransferWindowPhase.OPEN, open.phase)
        assertTrue(open.isOpen)

        // 99h before close -> ENDING_SOON
        val ending = com.barcelonafc.v2.data.TransferWindowManager.resolve(ws, closeMs - 99L * 3_600_000L)
        assertEquals(com.barcelonafc.v2.data.TransferWindowPhase.ENDING_SOON, ending.phase)
        assertTrue(ending.isOpen && ending.showOnWidget)

        // 2h after close -> HIDDEN & rolls over to Summer 2027
        val after = com.barcelonafc.v2.data.TransferWindowManager.resolve(ws, closeMs + 2L * 3_600_000L)
        assertEquals(com.barcelonafc.v2.data.TransferWindowPhase.HIDDEN, after.phase)
        assertEquals("Summer 2027", after.window.name)
    }
}
