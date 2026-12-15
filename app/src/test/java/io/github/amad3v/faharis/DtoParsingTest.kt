package io.github.amad3v.faharis

import io.github.amad3v.faharis.data.local.LibraryEntry
import io.github.amad3v.faharis.data.remote.AnimeDto
import io.github.amad3v.faharis.data.remote.MalJson
import io.github.amad3v.faharis.data.remote.NodePageDto
import io.github.amad3v.faharis.data.toCardPage
import io.github.amad3v.faharis.model.AnimeSeason
import io.github.amad3v.faharis.model.SeasonName
import io.github.amad3v.faharis.model.WatchStatus
import io.github.amad3v.faharis.model.episodesLabel
import io.github.amad3v.faharis.model.formatMediaType
import io.github.amad3v.faharis.model.toCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Shapes taken from real MAL v2 responses (trimmed).
 */
class DtoParsingTest {
  private val listPage =
    """
        {"data":[
          {"node":{"id":52991,"title":"Sousou no Frieren","main_picture":{"medium":"https://cdn.myanimelist.net/images/anime/1015/138006.jpg","large":"https://cdn.myanimelist.net/images/anime/1015/138006l.jpg"},
                   "mean":9.24,"media_type":"tv","num_episodes":28,"status":"finished_airing","start_season":{"year":2023,"season":"fall"},
                   "alternative_titles":{"synonyms":["Frieren at the Funeral"],"en":"Frieren: Beyond Journey's End","ja":"葬送のフリーレン"}},
           "list_status":{"status":"completed","score":10,"num_episodes_watched":28,"is_rewatching":false,"updated_at":"2024-03-23T10:00:00+00:00"}},
          {"node":{"id":63816,"title":"Sousou no Frieren: Ougonkyou-hen","main_picture":{"medium":"m.jpg"},"media_type":"tv","num_episodes":0,"status":"not_yet_aired","nsfw":"white"},
           "list_status":{"status":"plan_to_watch","score":0,"num_episodes_watched":0,"is_rewatching":false,"updated_at":"2026-12-01T09:00:00+00:00","priority":0}}
        ],
        "paging":{"next":"https://api.myanimelist.net/v2/users/@me/animelist?offset=2"}}
        """

  @Test
  fun `list page parses, unscored and unknown-length shows included`() {
    val page = MalJson.decodeFromString(NodePageDto.serializer(), listPage)
    assertEquals(2, page.data.size)

    val frieren = LibraryEntry.from(page.data[0].node, page.data[0].listStatus!!)
    assertEquals("https://cdn.myanimelist.net/images/anime/1015/138006l.jpg", frieren.pictureUrl)
    assertEquals("completed", frieren.status)
    assertEquals(10, frieren.score)
    assertEquals(2023, frieren.seasonYear)
    assertEquals("Frieren: Beyond Journey's End", frieren.titleEn)

    val upcoming = page.data[1].node
    assertNull(upcoming.mean)
    assertEquals(0, upcoming.numEpisodes)
    assertEquals("?", episodesLabel(upcoming.numEpisodes))
    assertEquals("m.jpg", LibraryEntry.from(upcoming, page.data[1].listStatus!!).pictureUrl)
    assertNull(LibraryEntry.from(upcoming, page.data[1].listStatus!!).titleEn)
  }

  @Test
  fun `card page keeps ranking and computes the next offset`() {
    val ranking =
      """{"data":[{"node":{"id":1,"title":"A","mean":9.0},"ranking":{"rank":1}},{"node":{"id":2,"title":"B"},"ranking":{"rank":2}}],
                "paging":{"next":"x"}}"""
    val page = MalJson.decodeFromString(NodePageDto.serializer(), ranking).toCardPage(offset = 30)
    assertEquals(listOf(1, 2), page.items.map { it.rank })
    assertEquals(32, page.nextOffset)

    val last = MalJson.decodeFromString(NodePageDto.serializer(), """{"data":[{"node":{"id":3,"title":"C"}}],"paging":{}}""")
    assertNull(last.toCardPage(offset = 60).nextOffset)
  }

  @Test
  fun `details parse with nested related anime and my status`() {
    val json =
      """
            {"id":52991,"title":"Sousou no Frieren","mean":9.24,"rank":1,"popularity":95,"num_episodes":28,
             "genres":[{"id":2,"name":"Adventure"}],"studios":[{"id":11,"name":"Madhouse"}],
             "my_list_status":{"status":"watching","score":0,"num_episodes_watched":5,"is_rewatching":false,"updated_at":"2026-01-01T00:00:00+00:00"},
             "related_anime":[{"node":{"id":59978,"title":"Sousou no Frieren 2nd Season","main_picture":{"medium":"x"},
                                "alternative_titles":{"en":"Frieren: Beyond Journey's End Season 2"}},"relation_type":"sequel","relation_type_formatted":"Sequel"}],
             "recommendations":[{"node":{"id":33352,"title":"Violet Evergarden"},"num_recommendations":42}],
             "broadcast":{"day_of_the_week":"friday","start_time":"23:00"}}
            """
    val anime = MalJson.decodeFromString(AnimeDto.serializer(), json)
    assertEquals("Madhouse", anime.studios.single().name)
    assertEquals(WatchStatus.Watching, WatchStatus.fromApi(anime.myListStatus?.status))
    assertEquals("Sequel", anime.relatedAnime.single().relationTypeFormatted)
    assertEquals(
      "Frieren: Beyond Journey's End Season 2",
      anime.relatedAnime
        .single()
        .node
        .toCard()
        .titleEn,
    )
    assertEquals(42, anime.recommendations.single().count)
    assertEquals("friday", anime.broadcast?.dayOfWeek)
  }

  @Test
  fun `related anime carry their own type, season and the user's status`() {
    // Shape of related_anime{alternative_titles,media_type,start_season,num_episodes,my_list_status,mean}.
    val json =
      """
            {"id":59978,"title":"Sousou no Frieren 2nd Season","related_anime":[
              {"node":{"id":52991,"title":"Sousou no Frieren","media_type":"tv","start_season":{"year":2023,"season":"fall"},
                       "num_episodes":28,"mean":9.24,"my_list_status":{"status":"completed","score":8,"num_episodes_watched":28}},
               "relation_type":"prequel","relation_type_formatted":"Prequel"},
              {"node":{"id":63816,"title":"Sousou no Frieren: Ougonkyou-hen","media_type":"tv","start_season":{"year":2027,"season":"fall"},
                       "num_episodes":0,"my_list_status":{"status":"plan_to_watch","score":0,"num_episodes_watched":0}},
               "relation_type":"sequel","relation_type_formatted":"Sequel"}]}
            """
    val related = MalJson.decodeFromString(AnimeDto.serializer(), json).relatedAnime
    assertEquals(listOf("prequel", "sequel"), related.map { it.relationType })
    val prequel = related[0].node
    assertEquals(WatchStatus.Completed, prequel.toCard().myStatus)
    assertEquals(2023, prequel.startSeason?.year)
    assertEquals(WatchStatus.PlanToWatch, related[1].node.toCard().myStatus)
    assertNull(related[1].node.mean)
  }

  @Test
  fun `finished-but-still-watching is detected only with a known total`() {
    val base =
      LibraryEntry(1, "x", null, null, "tv", "finished_airing", 6, null, null, null, "watching", 0, 6, false, null)
    assertTrue(base.looksFinished)
    assertFalse(base.copy(numEpisodes = 0).looksFinished)
    assertFalse(base.copy(status = "completed").looksFinished)
    assertFalse(base.copy(episodesWatched = 5).looksFinished)
  }

  @Test
  fun `seasons follow MAL's quarters`() {
    assertEquals(AnimeSeason(2026, SeasonName.Winter), AnimeSeason.of(LocalDate.of(2026, 1, 1)))
    assertEquals(AnimeSeason(2026, SeasonName.Spring), AnimeSeason.of(LocalDate.of(2026, 6, 30)))
    assertEquals(AnimeSeason(2026, SeasonName.Summer), AnimeSeason.of(LocalDate.of(2026, 7, 1)))
    assertEquals(AnimeSeason(2026, SeasonName.Fall), AnimeSeason.of(LocalDate.of(2026, 12, 14)))
  }

  @Test
  fun `media types read naturally`() {
    assertEquals("TV", formatMediaType("tv"))
    assertEquals("ONA", formatMediaType("ona"))
    assertEquals("Movie", formatMediaType("movie"))
    assertEquals("TV Special", formatMediaType("tv_special"))
    assertNull(formatMediaType("unknown"))
  }
}
