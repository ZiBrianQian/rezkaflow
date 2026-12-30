package com.rezkamodern.data

import com.rezkamodern.data.parser.BookmarksParser
import com.rezkamodern.data.parser.CategoriesParser
import com.rezkamodern.data.parser.CommentsParser
import com.rezkamodern.data.parser.FilmDetailsParser
import com.rezkamodern.data.parser.FilmsListParser
import com.rezkamodern.data.parser.SearchParser
import com.rezkamodern.data.parser.SeriesUpdatesParser
import com.rezkamodern.data.parser.WatchLaterParser
import com.rezkamodern.domain.model.FilmType
import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsersTest {

    private val baseUrl = "https://hdrezka.ag/"

    @Test
    fun `FilmsListParser parses full card and resolves relative urls`() {
        val html = """
            <div class="b-content__inline_items">
              <div class="b-content__inline_item" data-id="5544" data-url="/series/drama/5544-test-show.html">
                <div class="b-content__inline_item-cover">
                  <a href="/series/drama/5544-test-show.html">
                    <img src="//static.hdrezka.ag/i/poster.jpg" alt="Test" />
                    <span class="cat series"><i class="entity">Сериал</i><i class="b-category-bestrating">(8.4)</i></span>
                    <span class="info">2 сезон, 5 серия</span>
                  </a>
                </div>
                <div class="b-content__inline_item-link">
                  <a href="/series/drama/5544-test-show.html">Тестовый сериал</a>
                  <div>2024, США, Драма</div>
                </div>
              </div>
              <div class="b-content__inline_item" data-id="999">
                <div class="b-content__inline_item-cover">
                  <a href="https://hdrezka.ag/films/action/999-only-year.html">
                    <img src="/i/movie.jpg" />
                    <span class="cat films"></span>
                  </a>
                </div>
                <div class="b-content__inline_item-link">
                  <a href="/films/action/999-only-year.html">Только год</a>
                  <div>2023</div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val items = FilmsListParser.parse(html, baseUrl)

        assertEquals(2, items.size)
        val first = items[0]
        assertEquals(5544, first.id)
        assertEquals("Тестовый сериал", first.title)
        assertEquals("https://hdrezka.ag/series/drama/5544-test-show.html", first.url)
        assertEquals("https://static.hdrezka.ag/i/poster.jpg", first.posterUrl)
        assertEquals("2024", first.year)
        assertEquals("США", first.country)
        assertEquals("Драма", first.genre)
        assertEquals("8.4", first.ratingKp)
        assertEquals(FilmType.SERIES, first.type)
        assertEquals("2 сезон, 5 серия", first.subInfo)

        val second = items[1]
        assertEquals(999, second.id)
        assertEquals("https://hdrezka.ag/i/movie.jpg", second.posterUrl)
        assertEquals("2023", second.year)
        assertEquals("", second.country)
        assertEquals(FilmType.FILM, second.type)
    }

    @Test
    fun `FilmDetailsParser parses movie metadata, people, voices, initCDN JSON, schedule, collection, related, bookmarks`() {
        val rawStreams = "[720p]https://cdn.example.com/720.mp4 or https://cdn.example.com/720.m3u8"
        val encodedStreams = "#h" + rawStreams.encodeUtf8().base64()

        val html = """
            <html>
            <head>
              <meta property="og:type" content="video.tv_show" />
            </head>
            <body>
              <div class="b-post__title"><h1>Во все тяжкие</h1></div>
              <div class="b-post__origtitle">Breaking Bad</div>
              <div class="b-post__description_text">Школьный учитель химии...</div>
              <div class="b-sidecover">
                <a href="//static.hdrezka.ag/i/full.jpg">
                  <img src="/i/thumb.jpg" />
                </a>
              </div>
              <div class="b-userset__fav_holder" data-post_id="646"></div>
              <table class="b-post__info">
                <tbody>
                  <tr>
                    <td><h2>Рейтинги</h2>:</td>
                    <td>
                      <span class="b-post__info_rates imdb"><span class="bold">9.5</span> <i>(2 100 000)</i></span>
                      <span class="b-post__info_rates kp"><span class="bold">8.9</span> <i>(650 000)</i></span>
                    </td>
                  </tr>
                  <tr>
                    <td><h2>Дата выхода</h2>:</td>
                    <td>20 января <a href="/year/2008/">2008 года</a></td>
                  </tr>
                  <tr>
                    <td><h2>Страна</h2>:</td>
                    <td><a href="/country/usa/">США</a></td>
                  </tr>
                  <tr>
                    <td><h2>Жанр</h2>:</td>
                    <td><span itemprop="genre">Драма</span>, <span itemprop="genre">Криминал</span></td>
                  </tr>
                  <tr>
                    <td><h2>Время</h2>:</td>
                    <td itemprop="duration">47 мин.</td>
                  </tr>
                </tbody>
              </table>
              <div class="b-post__rating">
                <span class="num">9.1</span>
                <span class="votes"><span>15420</span></span>
              </div>
              <div class="persons-list-holder">
                <span class="inline"><h2>Режиссер</h2></span>
                <span class="person-name-item" data-id="11" data-photo="//static.hdrezka.ag/p/11.jpg" data-job="director">
                  <a href="/person/11-vince/"><span itemprop="name">Винс Гиллиган</span></a>
                </span>
              </div>
              <div class="persons-list-holder">
                <span class="inline"><h2>В ролях актеры</h2></span>
                <span class="person-name-item" data-id="22" data-photo="/p/22.jpg" data-job="actor">
                  <a href="/person/22-bryan/"><span itemprop="name">Брайан Крэнстон</span></a>
                </span>
              </div>
              <ul id="translators-list">
                <li class="b-translator__item active" data-translator_id="1" title="LostFilm" data-camrip="0" data-ads="0" data-director="0">LostFilm</li>
                <li class="b-translator__item b-prem_translator" data-translator_id="2" title="HDRezka Studio" data-camrip="0" data-ads="1" data-director="0">
                  HDRezka Studio <img alt="Украинский" src="/flags/ua.png" />
                </li>
              </ul>
              <ul class="b-simple_seasons__list">
                <li class="b-simple_season__item active" data-tab_id="1">Сезон 1</li>
              </ul>
              <ul id="simple-episodes-list-1" class="b-simple_episodes__list">
                <li class="b-simple_episode__item" data-season_id="1" data-episode_id="1">Серия 1</li>
                <li class="b-simple_episode__item active" data-season_id="1" data-episode_id="2">Серия 2</li>
              </ul>
              <script>
                sof.tv.initCDNSeriesEvents(646, 1, 1, 2, false, 'hdrezka.ag', false, {"id":646,"streams":"$encodedStreams","subtitle":"[Русский]https://sub.example.com/ru.vtt","thumbnails":"/thumbs/646.vtt"});
              </script>
              <div class="b-post__schedule">
                <div class="b-post__schedule_block">
                  <div class="b-post__schedule_block_title"><div class="title">Сезон 1</div></div>
                  <div class="b-post__schedule_list">
                    <table><tbody>
                      <tr>
                        <td class="td-1">1 серия</td>
                        <td class="td-2"><b>Pilot</b></td>
                        <td class="td-3"><i class="watched" data-id="1001"></i></td>
                        <td class="td-4">20 янв 2008</td>
                        <td class="td-5">вышла</td>
                      </tr>
                    </tbody></table>
                  </div>
                </div>
              </div>
              <div class="b-post__partcontent_item">
                <div class="num">1</div>
                <div class="title"><a href="/series/drama/646-bb.html">Во все тяжкие</a></div>
                <div class="year">2008</div>
                <div class="rating"><i>8.9</i></div>
              </div>
              <div class="b-post__lastnews">
                <div class="b-content__inline_item" data-id="777">
                  <div class="b-content__inline_item-cover"><a href="/series/drama/777-bcs.html"><img src="/i/bcs.jpg" /></a></div>
                  <div class="b-content__inline_item-link"><a href="/series/drama/777-bcs.html">Лучше звоните Солу</a></div>
                  <div class="misc">2015, США, Драма</div>
                </div>
              </div>
              <div class="hd-label-row">
                <input type="checkbox" value="10" checked="checked" />
                <label>Смотрю <b>12</b></label>
              </div>
            </body>
            </html>
        """.trimIndent()

        val details = FilmDetailsParser.parse(html, "${baseUrl}series/drama/646-bb.html", baseUrl)

        assertEquals(646, details.id)
        assertEquals("Во все тяжкие", details.title)
        assertEquals("Breaking Bad", details.originalTitle)
        assertEquals("https://hdrezka.ag/i/thumb.jpg", details.posterUrl)
        assertEquals("https://static.hdrezka.ag/i/full.jpg", details.fullPosterUrl)
        assertEquals("9.5", details.ratingImdb)
        assertEquals("2 100 000", details.votesImdb)
        assertEquals("8.9", details.ratingKp)
        assertEquals("9.1", details.ratingHr)
        assertEquals("15420", details.votesHr)
        assertEquals("2008", details.year)
        assertEquals("47 мин.", details.runtime)
        assertEquals(listOf("США"), details.countries)
        assertEquals(listOf("Драма", "Криминал"), details.genres)
        assertTrue(details.isSeries)
        assertFalse(details.isPendingRelease)

        assertEquals(1, details.directors.size)
        assertEquals("Винс Гиллиган", details.directors[0].name)
        assertEquals(1, details.actors.size)
        assertEquals("Брайан Крэнстон", details.actors[0].name)

        assertEquals(2, details.voices.size)
        assertTrue(details.voices[0].isActive)
        assertTrue(details.voices[1].isPremium)
        assertEquals("1", details.voices[1].isAds)
        assertTrue(details.voices[1].name.contains("Украинский"))
        assertEquals("1", details.lastVoiceId)
        assertEquals("1", details.lastSeason)
        assertEquals("2", details.lastEpisode)

        assertEquals(1, details.defaultSeasons.size)
        assertEquals(2, details.defaultSeasons[0].episodes.size)
        assertEquals(1, details.defaultStreams.size)
        assertEquals("720p", details.defaultStreams[0].quality)
        assertEquals(1, details.defaultSubtitles.size)
        assertEquals("Русский", details.defaultSubtitles[0].lang)

        assertEquals(1, details.schedule.size)
        assertTrue(details.schedule[0].items[0].isWatched)
        assertEquals(1001, details.schedule[0].items[0].watchId)

        assertEquals(1, details.collection.size)
        assertEquals("Во все тяжкие", details.collection[0].title)
        assertEquals(1, details.related.size)
        assertEquals("Лучше звоните Солу", details.related[0].title)
        assertEquals("2015", details.related[0].year)

        assertEquals(1, details.bookmarks.size)
        assertEquals("10", details.bookmarks[0].id)
        assertTrue(details.bookmarks[0].isChecked)
        assertEquals(12, details.bookmarks[0].count)
    }

    @Test
    fun `FilmDetailsParser falls back to URL id and handles movie meta`() {
        val html = """
            <html>
              <head><meta property="og:type" content="video.movie" /></head>
              <body>
                <div class="b-post__title"><h1>Матрица</h1></div>
              </body>
            </html>
        """.trimIndent()
        val details = FilmDetailsParser.parse(html, "${baseUrl}films/sci-fi/301-matrix.html", baseUrl)
        assertEquals(301, details.id)
        assertFalse(details.isSeries)
        assertTrue(details.defaultStreams.isEmpty())
    }

    @Test
    fun `FilmDetailsParser parseSeasons extracts seasons and episodes`() {
        val seasonsHtml = """<li class="b-simple_season__item" data-tab_id="2">Второй сезон</li>"""
        val episodesHtml = """
            <ul id="simple-episodes-list-2" class="b-simple_episodes__list">
              <li class="b-simple_episode__item" data-season_id="2" data-episode_id="10">Серия 10</li>
            </ul>
        """.trimIndent()
        val seasons = FilmDetailsParser.parseSeasons(episodesHtml, seasonsHtml)
        assertEquals(1, seasons.size)
        assertEquals("2", seasons[0].seasonId)
        assertEquals("Второй сезон", seasons[0].title)
        assertEquals("10", seasons[0].episodes[0].episodeId)
    }

    @Test
    fun `CategoriesParser skips single items and parses genres and years`() {
        val html = """
            <ul class="b-topnav__items">
              <li class="b-topnav__item single"><a class="b-topnav__item-link" href="/new/">Новинки</a></li>
              <li class="b-topnav__item">
                <a class="b-topnav__item-link" href="/films/">Фильмы</a>
                <select class="select-category">
                  <option value="0">Все жанры</option>
                  <option value="/films/action/">Боевики</option>
                  <option value="/films/drama/">Драмы</option>
                </select>
                <select class="select-year">
                  <option value="0">Год</option>
                  <option value="2025">2025</option>
                  <option value="2024">2024</option>
                </select>
              </li>
            </ul>
        """.trimIndent()

        val catalog = CategoriesParser.parse(html, baseUrl)
        assertEquals(1, catalog.groups.size)
        assertEquals("Фильмы", catalog.groups[0].title)
        assertEquals(2, catalog.groups[0].genres.size)
        assertEquals("https://hdrezka.ag/films/action/", catalog.groups[0].genres[0].url)
        assertEquals(listOf("2025", "2024"), catalog.years)
    }

    @Test
    fun `SearchParser parses quick search suggestions`() {
        val html = """
            <ul>
              <li><a href="/animation/fantasy/123-naruto.html"><span class="enty">Наруто</span> (2002) <span class="rating"><i>7.7</i></span></a></li>
            </ul>
        """.trimIndent()
        val results = SearchParser.parseQuickSearch(html, baseUrl)
        assertEquals(1, results.size)
        assertEquals(123, results[0].id)
        assertEquals("Наруто", results[0].title)
        assertEquals("2002", results[0].year)
        assertEquals("7.7", results[0].ratingKp)
        assertEquals(FilmType.ANIME, results[0].type)
    }

    @Test
    fun `WatchLaterParser skips header row and extracts poster and title`() {
        val html = """
            <div class="b-videosaves__list">
              <div class="b-videosaves__list_item b-videosaves__list_item_head"><div>Название</div></div>
              <div class="b-videosaves__list_item" id="videosave-42">
                <div class="date">29.12.2026</div>
                <div class="title"><a href="/series/100-show.html">Шоу</a> <small>(2025)</small></div>
                <div class="info">1 сезон 3 серия</div>
                <a data-cover_url="//static.hdrezka.ag/i/show.jpg"></a>
              </div>
            </div>
        """.trimIndent()
        val items = WatchLaterParser.parse(html, baseUrl)
        assertEquals(1, items.size)
        assertEquals("42", items[0].id)
        assertEquals("Шоу (2025)", items[0].title)
        assertEquals("https://static.hdrezka.ag/i/show.jpg", items[0].posterUrl)
    }

    @Test
    fun `BookmarksParser extracts categories and counts`() {
        val html = """
            <div class="b-favorites_content__cats_list_item" data-cat_id="5">
              <a class="b-favorites_content__cats_list_link" href="/favorites/5/">
                <span class="name">Смотреть позже</span>
                <span class="num-holder"><b>24</b></span>
              </a>
            </div>
        """.trimIndent()
        val cats = BookmarksParser.parseCategories(html, baseUrl)
        assertEquals(1, cats.size)
        assertEquals("5", cats[0].id)
        assertEquals("Смотреть позже", cats[0].name)
        assertEquals(24, cats[0].count)
        assertEquals("https://hdrezka.ag/favorites/5/", cats[0].url)
    }

    @Test
    fun `SeriesUpdatesParser strips expand suffix and parses tracked episodes`() {
        val html = """
            <div class="b-seriesupdate__block">
              <div class="b-seriesupdate__block_date">Сегодня развернуть</div>
              <ul>
                <li class="b-seriesupdate__block_list_item tracked">
                  <a class="b-seriesupdate__block_list_link" href="/series/200-test.html">Сериал X</a>
                  <span class="season">2 сезон</span>
                  <span class="cell">4 серия <i>(LostFilm)</i></span>
                </li>
              </ul>
            </div>
        """.trimIndent()
        val groups = SeriesUpdatesParser.parse(html, baseUrl)
        assertEquals(1, groups.size)
        assertEquals("Сегодня", groups[0].dateLabel)
        assertEquals(1, groups[0].items.size)
        assertEquals("2 сезон", groups[0].items[0].season)
        assertEquals("4 серия", groups[0].items[0].episode)
        assertEquals("LostFilm", groups[0].items[0].voiceName)
        assertTrue(groups[0].items[0].isTracked)
    }

    @Test
    fun `CommentsParser isolates nested replies and parses likes`() {
        val html = """
            <ol class="comments-tree-list">
              <li class="comments-tree-item" data-indent="0">
                <div id="comment-id-101">
                  <div class="ava"><img src="/ava/1.jpg" /></div>
                  <span class="name">Иван</span>
                  <span class="date">29 декабря 2026</span>
                  <div class="text"><div>Отличный фильм!</div></div>
                  <span class="b-comment__likes_count"><i>7</i></span>
                  <span class="show-likes-comment disabled"></span>
                </div>
                <ol>
                  <li class="comments-tree-item" data-indent="1">
                    <div id="comment-id-102">
                      <div class="ava"><img src="//cdn.example.com/ava/2.jpg" /></div>
                      <span class="name">Анна</span>
                      <span class="date">29 декабря 2026</span>
                      <div class="text"><div>Согласна</div></div>
                      <span class="b-comment__likes_count"><i>2</i></span>
                    </div>
                  </li>
                </ol>
              </li>
            </ol>
        """.trimIndent()
        val comments = CommentsParser.parse(html, baseUrl)
        assertEquals(2, comments.size)
        assertEquals(101, comments[0].id)
        assertEquals("Иван", comments[0].author)
        assertEquals("Отличный фильм!", comments[0].text)
        assertEquals(7, comments[0].likes)
        assertTrue(comments[0].isLiked)
        assertEquals(0, comments[0].indent)

        assertEquals(102, comments[1].id)
        assertEquals("Анна", comments[1].author)
        assertEquals("https://cdn.example.com/ava/2.jpg", comments[1].avatarUrl)
        assertEquals(2, comments[1].likes)
        assertFalse(comments[1].isLiked)
        assertEquals(1, comments[1].indent)
        assertNull(comments.find { it.id == 999 })
    }
}
