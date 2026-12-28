package com.barcelonafc.v2.data

import com.barcelonafc.v2.R
import java.util.Locale

object CrestResolver {
    fun resForTeam(name: String): Int {
        val n = name.lowercase(Locale.ENGLISH)
        return when {
            n.contains("barcelona") -> R.drawable.crest_barcelona
            n.contains("espanyol") -> R.drawable.crest_espanyol
            n.contains("real madrid") -> R.drawable.crest_real_madrid
            n.contains("atlético") || n.contains("atletico") -> R.drawable.crest_atletico_madrid
            n.contains("sociedad") -> R.drawable.crest_real_sociedad
            n.contains("osasuna") -> R.drawable.crest_osasuna
            n.contains("valencia") -> R.drawable.crest_valencia
            n.contains("sevilla") -> R.drawable.crest_sevilla
            n.contains("athletic") -> R.drawable.crest_athletic_club
            n.contains("villarreal") -> R.drawable.crest_villarreal
            n.contains("betis") -> R.drawable.crest_real_betis
            n.contains("celta") -> R.drawable.crest_celta_vigo
            n.contains("alavés") || n.contains("alaves") -> R.drawable.crest_alaves
            n.contains("getafe") -> R.drawable.crest_getafe
            n.contains("rayo") -> R.drawable.crest_rayo_vallecano
            n.contains("elche") -> R.drawable.crest_elche
            n.contains("levante") -> R.drawable.crest_levante
            n.contains("málaga") || n.contains("malaga") -> R.drawable.crest_malaga
            n.contains("deportivo") -> R.drawable.crest_deportivo
            n.contains("racing") -> R.drawable.crest_racing_santander
            n.contains("zaragoza") -> R.drawable.crest_real_zaragoza
            n.contains("city") -> R.drawable.crest_man_city
            n.contains("psg") || n.contains("paris") -> R.drawable.crest_psg
            n.contains("sporting") -> R.drawable.crest_sporting_cp
            n.contains("villa") -> R.drawable.crest_aston_villa
            n.contains("feyenoord") -> R.drawable.crest_feyenoord
            n.contains("galatasaray") -> R.drawable.crest_galatasaray
            n.contains("como") -> R.drawable.crest_como
            n.contains("sabah") -> R.drawable.crest_sabah
            else -> R.drawable.crest_barcelona
        }
    }

    fun shortName(name: String): String {
        return when {
            name.contains("Barcelona", true) -> "BARCELONA"
            name.contains("Atlético", true) || name.contains("Atletico", true) -> "ATLÉTICO"
            name.contains("Real Sociedad", true) -> "SOCIEDAD"
            name.contains("Real Madrid", true) -> "R. MADRID"
            name.contains("Real Zaragoza", true) -> "ZARAGOZA"
            name.contains("Manchester City", true) -> "MAN CITY"
            name.contains("Racing", true) -> "RACING"
            name.contains("Como", true) -> "COMO"
            name.contains("TBD", true) -> "TBD"
            else -> name.uppercase(Locale.ENGLISH)
        }
    }

    fun compactName(name: String): String {
        return when {
            name.contains("Barcelona", true) -> "BARCA"
            name.contains("Real Madrid", true) -> "RMA"
            name.contains("Atlético", true) || name.contains("Atletico", true) -> "ATM"
            name.contains("Real Sociedad", true) -> "RSO"
            name.contains("Manchester City", true) -> "MCI"
            name.contains("Real Zaragoza", true) -> "ZAR"
            name.contains("Espanyol", true) -> "ESP"
            name.contains("Osasuna", true) -> "OSA"
            name.contains("Sporting", true) -> "SCP"
            name.contains("Como", true) -> "COM"
            else -> name.take(3).uppercase(Locale.ENGLISH)
        }
    }
}
