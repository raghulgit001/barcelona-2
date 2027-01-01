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

    @Test
    fun liveClockAndStoppageTimeTrackedAccurately() {
        val htFixtures = listOf(
            sampleFixtures()[0].copy(status = "HT", hs = 1, `as` = 0, liveClock = "45'+3'"),
            sampleFixtures()[1]
        )
        val htState = MatchStateMachine.resolveWidgetState(htFixtures, espKo + 50L * 60_000L)!!
        assertEquals(WidgetMode.LIVE, htState.mode)
        assertEquals("● HT · 45'+3'", htState.statusText)
        assertEquals(45, htState.liveMinute)

        val stoppageFixtures = listOf(
            sampleFixtures()[0].copy(status = "1H", hs = 1, `as` = 0, liveClock = "45'+11'"),
            sampleFixtures()[1]
        )
        val stopState = MatchStateMachine.resolveWidgetState(stoppageFixtures, espKo + 56L * 60_000L)!!
        assertEquals("● LIVE 45'+11'", stopState.statusText)

        val h2Fixtures = listOf(
            sampleFixtures()[0].copy(status = "2H", hs = 1, `as` = 0, liveClock = "46'"),
            sampleFixtures()[1]
        )
        val h2State = MatchStateMachine.resolveWidgetState(h2Fixtures, espKo + 62L * 60_000L)!!
        assertEquals("● LIVE 46'", h2State.statusText)
        assertEquals(46, h2State.liveMinute)

        // Offline NS past kickoff -> honest LIVE · SYNC with NO fake minute
        val offlineState = MatchStateMachine.resolveWidgetState(sampleFixtures(), espKo + 58L * 60_000L)!!
        assertEquals(WidgetMode.LIVE, offlineState.mode)
        assertEquals("● LIVE · SYNC", offlineState.statusText)
        assertEquals(null, offlineState.liveMinute)

        // Offline NS after 2h with no score -> AWAITING FT (not fake FT · FT)
        val waitFt = MatchStateMachine.resolveWidgetState(sampleFixtures(), espKo + 125L * 60_000L)!!
        assertEquals("● AWAITING FT", waitFt.statusText)

        // ESPN ISO format without seconds parses cleanly
        assertNotNull(com.barcelonafc.v2.data.LiveMatchClient.parseEspnUtc("2027-01-02T20:00Z"))
        assertEquals("HT", com.barcelonafc.v2.data.LiveMatchClient.mapEspnStatus("STATUS_HALFTIME", 1, false))
        assertEquals("2H", com.barcelonafc.v2.data.LiveMatchClient.mapEspnStatus("STATUS_SECOND_HALF", 2, false))
        assertEquals("FT", com.barcelonafc.v2.data.LiveMatchClient.mapEspnStatus("STATUS_FULL_TIME", 2, true))
    }

    @Test
    fun autoSelectActiveMatchWorks() {
        val fixtures = listOf(
            sampleFixtures()[0].copy(status = "FT", hs = 2, `as` = 0, finishedAtMillis = espKo + 110L * 60_000L),
            sampleFixtures()[1].copy(status = "2H", hs = 1, `as` = 1, liveClock = "52'")
        )
        val picked = MatchStateMachine.resolveActiveMatchId(
            fixtures, espKo + 180L * 60_000L, setOf("esp-bar", "osa-bar"), "esp-bar"
        )
        assertEquals("osa-bar", picked)
    }

    @Test
    fun liveStandingsAndFormUpdateCleanly() {
        val baseFeed = com.barcelonafc.v2.data.BarcelonaFeed(
            version = "2026-12-28", season = "2026–27", coach = "Hansi Flick", streakText = "17W 0D 1L",
            laLigaPos = 1, laLigaPts = 51, laLigaGap = "+8", laLigaForm = listOf("W", "W", "W", "W", "W"),
            uclPos = 2, uclPts = 15,
            broadcastIndia = emptyMap(), availability = emptyList(), matches = emptyMap(),
            fixtures = listOf(
                sampleFixtures()[0].copy(status = "FT", hs = 1, `as` = 3, res = "W"),
                sampleFixtures()[1].copy(status = "FT", hs = 2, `as` = 0, res = "L")
            ),
            laLigaTable = emptyList(), uclTable = emptyList(),
            squad = emptyList(), leaders = emptyList(), yearStats = emptyList()
        )
        val table = listOf(
            com.barcelonafc.v2.data.StandingRow(1, "FC Barcelona", 19, 18, 0, 1, 74, 19, "+55", 54, emptyList(), "ucl", null),
            com.barcelonafc.v2.data.StandingRow(2, "Real Madrid", 19, 14, 3, 2, 42, 18, "+24", 45, emptyList(), "ucl", null)
        )
        val overlay = com.barcelonafc.v2.data.LiveStandingsOverlay(
            leagueTable = table, leaguePos = 1, leaguePts = 54,
            leagueGap = com.barcelonafc.v2.data.LiveMatchClient.computeGapText(1, 54, table),
            streakText = "18W 0D 1L", uclTable = emptyList(), uclPos = null, uclPts = null,
            fetchedAtMillis = espKo + 7200_000L
        )
        val updated = com.barcelonafc.v2.data.LiveMatchClient.applyStandings(baseFeed, overlay)
        assertEquals(54, updated.laLigaPts)
        assertEquals("+9 lead", updated.laLigaGap)
        assertEquals("18W 0D 1L", updated.streakText)
        assertEquals(listOf("W", "L"), updated.laLigaForm)
        assertEquals(listOf("W", "L"), updated.laLigaTable.first().form)
    }

    @Test
    fun finishedAtClampingAndShootoutAndScheduleWork() {
        val ko = espKo
        // Fetched 6 hours late (e.g. after updating the app) -> clamped to ko + 120m (NOT ko + 6h!)
        val lateFt = com.barcelonafc.v2.data.LiveMatchClient.estimateFinishedAt("FT", ko, ko + 6L * 3_600_000L, null)
        assertEquals(ko + 120L * 60_000L, lateFt)

        // Bogus cached finishedAt from previous version (ko + 5h) -> also clamped cleanly!
        val clamped = com.barcelonafc.v2.data.LiveMatchClient.estimateFinishedAt("FT", ko, ko + 25L * 3_600_000L, ko + 5L * 3_600_000L)
        assertEquals(ko + 120L * 60_000L, clamped)

        // Caught live near real whistle (ko + 112m) -> preserved verbatim!
        val realFt = com.barcelonafc.v2.data.LiveMatchClient.estimateFinishedAt("FT", ko, ko + 112L * 60_000L, null)
        assertEquals(ko + 112L * 60_000L, realFt)

        // AET / PEN_FT durations respected
        assertEquals(ko + 165L * 60_000L, com.barcelonafc.v2.data.LiveMatchClient.estimateFinishedAt("AET", ko, ko + 8L * 3_600_000L, null))
        assertEquals(ko + 180L * 60_000L, com.barcelonafc.v2.data.LiveMatchClient.estimateFinishedAt("PEN_FT", ko, ko + 8L * 3_600_000L, null))

        // Penalty shootout winner is WIN (not DRAW!) and formats scoreText cleanly
        val penWin = sampleFixtures()[0].copy(status = "PEN_FT", hs = 1, `as` = 1, penH = 4, penA = 5)
        assertEquals("WIN", penWin.barcaOutcome)
        assertEquals("1 – 1 (4–5 pen)", penWin.scoreText)

        // POSTP/CANC skipped by state machine
        val postp = com.barcelonafc.v2.data.LiveMatchClient.mapEspnStatus("STATUS_POSTPONED", 0, false)
        assertEquals("POSTP", postp)
    }

    @Test
    fun rolloverNeverFallsBackToPreviousMatchAndOpponentsDoNotCollide() {
        val rawFixtures = listOf(
            sampleFixtures()[0].copy(
                status = "FT", hs = 1, `as` = 3, res = "W",
                finishedAtMillis = espKo + 120L * 60_000L, detailId = "esp-bar"
            ),
            sampleFixtures()[1].copy(
                status = "NS", kickoffMillis = osaKo,
                timeIST = "1:30 AM IST", detailId = null
            )
        )
        val baseFeed = com.barcelonafc.v2.data.BarcelonaFeed(
            version = "2026-12-28", season = "2026–27", coach = "Hansi Flick", streakText = "18W 0D 1L",
            laLigaPos = 1, laLigaPts = 54, laLigaGap = "+9 lead", laLigaForm = listOf("W", "W", "W", "W", "W"),
            uclPos = 2, uclPts = 15, broadcastIndia = emptyMap(), availability = emptyList(),
            matches = emptyMap(), fixtures = rawFixtures, laLigaTable = emptyList(), uclTable = emptyList(),
            squad = emptyList(), leaders = emptyList(), yearStats = emptyList()
        )
        val ensured = com.barcelonafc.v2.data.LiveMatchClient.ensureMatchDetails(baseFeed)
        val picked = MatchStateMachine.resolveActiveMatchId(
            ensured.fixtures, espKo + 27L * 3_600_000L, ensured.matches.keys, "esp-bar"
        )
        assertEquals("osa-bar", picked)
        assertEquals("osa-bar", ensured.fixtures.first { it.id == "osa-bar" }.detailId)
        assertEquals("1:30 AM IST", ensured.matches["osa-bar"]!!.timeIST)

        // Real Madrid and Real Sociedad must NOT collide in applySchedule
        val rmaFix = sampleFixtures()[1].copy(id = "bar-rma", home = "FC Barcelona", away = "Real Madrid")
        val rsoSched = sampleFixtures()[1].copy(id = "espn-555", home = "FC Barcelona", away = "Real Sociedad")
        val afterSched = com.barcelonafc.v2.data.LiveMatchClient.applySchedule(
            baseFeed.copy(fixtures = listOf(rmaFix)), listOf(rsoSched)
        )
        assertEquals(2, afterSched.fixtures.size)

        // Exact ESPN team ID matching prevents Real Sociedad goals from colliding with Real Madrid
        val summaryJson = """
            {
              "header": {
                "competitions": [{
                  "date": "2027-01-10T20:00Z",
                  "status": {"period": 2, "displayClock": "60'", "type": {"name": "STATUS_SECOND_HALF", "completed": false, "shortDetail": "60'"}},
                  "competitors": [
                    {"homeAway": "home", "score": "1", "team": {"id": "86", "displayName": "Real Madrid"}},
                    {"homeAway": "away", "score": "1", "team": {"id": "89", "displayName": "Real Sociedad"}}
                  ]
                }]
              },
              "keyEvents": [{
                "type": {"type": "goal"},
                "clock": {"displayValue": "40'"},
                "team": {"id": "89", "displayName": "Real Sociedad"},
                "participants": [{"athlete": {"displayName": "Takefusa Kubo"}}]
              }]
            }
        """.trimIndent()
        val parsed = com.barcelonafc.v2.data.LiveMatchClient.parseSummaryJson(
            "777", "esp.1", "La Liga", summaryJson, osaKo + 3600_000L
        )!!
        assertEquals("away", parsed.events[0].team)
    }
}
