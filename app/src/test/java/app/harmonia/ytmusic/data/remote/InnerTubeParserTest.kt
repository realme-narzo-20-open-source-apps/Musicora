package app.harmonia.ytmusic.data.remote

import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.CollectionType
import app.harmonia.ytmusic.data.model.TrackBrowseItem
import app.harmonia.ytmusic.data.model.formatDurationMs
import app.harmonia.ytmusic.data.model.normalizeThumbnailUrl
import app.harmonia.ytmusic.data.model.parseDurationTextToMs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeParserTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parseHomeSections_filtersAdsAndUpsellShelves_andNormalizesThumbnails() {
        val raw = """
        {
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [{
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicTastebuilderShelfRenderer": {
                            "title": { "runs": [{ "text": "Promo Shelf" }] }
                          }
                        },
                        {
                          "mealbarPromoRenderer": {
                            "messageTitle": { "runs": [{ "text": "Upgrade Upsell" }] }
                          }
                        },
                        {
                          "adSlotRenderer": {}
                        },
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": { "runs": [{ "text": "Quick Picks" }] }
                              }
                            },
                            "contents": [
                              {
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "vid_001" },
                                  "thumbnail": {
                                    "musicThumbnailRenderer": {
                                      "thumbnail": {
                                        "thumbnails": [{ "url": "https://lh3.googleusercontent.com/abc=w1200-h1200-l90-rj" }]
                                      }
                                    }
                                  },
                                  "flexColumns": [
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Acoustic Horizon" }] } } },
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": {
                                          "runs": [
                                            {
                                              "text": "Indie Ensemble",
                                              "navigationEndpoint": {
                                                "browseEndpoint": {
                                                  "browseId": "UC_ARTIST_1",
                                                  "browseEndpointContextSupportedConfigs": {
                                                    "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ARTIST" }
                                                  }
                                                }
                                              }
                                            },
                                            { "text": " • " },
                                            { "text": "3:42" }
                                          ]
                                        }
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }]
            }
          }
        }
        """.trimIndent()

        val sections = InnerTubeParser.parseHomeSections(json.parseToJsonElement(raw).jsonObject)
        assertEquals(1, sections.size)
        assertEquals("Quick Picks", sections[0].title)
        assertTrue(sections[0].isTrackRowLayout)
        val track = (sections[0].items[0] as TrackBrowseItem).track
        assertEquals("vid_001", track.videoId)
        assertEquals("Acoustic Horizon", track.title)
        assertEquals("Indie Ensemble", track.artist)
        assertEquals("UC_ARTIST_1", track.artistId)
        assertEquals("3:42", track.durationText)
        assertEquals(222_000L, track.durationMs)
        assertTrue(track.thumbnailUrl.contains("=w256-h256"))
        assertFalse(track.thumbnailUrl.contains("w1200"))
    }

    @Test
    fun parseSearch_parsesTracksCollectionsAndContinuation() {
        val raw = """
        {
          "contents": {
            "tabbedSearchResultsRenderer": {
              "tabs": [{
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [
                        { "statementBannerRenderer": {} },
                        {
                          "musicShelfRenderer": {
                            "contents": [
                              {
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "song_xyz" },
                                  "flexColumns": [
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Midnight Focus" }] } } },
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Synth Lab" }, { "text": " • " }, { "text": "4:10" }] } } }
                                  ]
                                }
                              },
                              {
                                "musicResponsiveListItemRenderer": {
                                  "navigationEndpoint": {
                                    "browseEndpoint": {
                                      "browseId": "MPREb_ALBUM_99",
                                      "browseEndpointContextSupportedConfigs": {
                                        "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ALBUM" }
                                      }
                                    }
                                  },
                                  "flexColumns": [
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Ambient Study" }] } } },
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Album • Synth Lab" }] } } }
                                  ]
                                }
                              }
                            ],
                            "continuations": [{
                              "nextContinuationData": { "continuation": "CONT_TOKEN_42" }
                            }]
                          }
                        }
                      ]
                    }
                  }
                }
              }]
            }
          }
        }
        """.trimIndent()

        val result = InnerTubeParser.parseSearch(json.parseToJsonElement(raw).jsonObject)
        assertEquals(1, result.tracks.size)
        assertEquals("song_xyz", result.tracks[0].videoId)
        assertEquals(1, result.collections.size)
        val col: CollectionBrowseItem = result.collections[0]
        assertEquals("MPREb_ALBUM_99", col.id)
        assertEquals(CollectionType.ALBUM, col.type)
        assertEquals("CONT_TOKEN_42", result.continuationToken)
    }

    @Test
    fun parseSearch_unwrapsItemSectionRendererForAllTab() {
        val raw = """
        {
          "contents": {
            "tabbedSearchResultsRenderer": {
              "tabs": [{
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "all_tab_song_1" },
                                  "flexColumns": [
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Horizon Echo" }] } } },
                                    { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [{ "text": "Ambient Duo" }, { "text": " • " }, { "text": "3:05" }] } } }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }]
            }
          }
        }
        """.trimIndent()

        val result = InnerTubeParser.parseSearch(json.parseToJsonElement(raw).jsonObject)
        assertEquals(1, result.tracks.size)
        assertEquals("all_tab_song_1", result.tracks[0].videoId)
    }

    @Test
    fun parseNextAndLyrics_extractsRadioQueueAndLyricsBrowseId() {
        val nextRaw = """
        {
          "contents": {
            "singleColumnMusicWatchNextResultsRenderer": {
              "tabbedRenderer": {
                "watchNextTabbedResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "title": "Up next",
                        "content": {
                          "musicQueueRenderer": {
                            "content": {
                              "playlistPanelRenderer": {
                                "contents": [
                                  {
                                    "playlistPanelVideoRenderer": {
                                      "videoId": "seed_1",
                                      "title": { "runs": [{ "text": "Track One" }] },
                                      "longBylineText": { "runs": [{ "text": "Artist A" }] },
                                      "lengthText": { "runs": [{ "text": "2:55" }] }
                                    }
                                  },
                                  {
                                    "playlistPanelVideoRenderer": {
                                      "videoId": "radio_2",
                                      "title": { "runs": [{ "text": "Track Two" }] },
                                      "longBylineText": { "runs": [{ "text": "Artist B" }] },
                                      "lengthText": { "runs": [{ "text": "3:15" }] }
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        }
                      }
                    },
                    {
                      "tabRenderer": {
                        "title": "Lyrics",
                        "endpoint": {
                          "browseEndpoint": { "browseId": "MPLYt_LYRICS_99" }
                        }
                      }
                    }
                  ]
                }
              }
            }
          }
        }
        """.trimIndent()

        val nextResult = InnerTubeParser.parseNext(json.parseToJsonElement(nextRaw).jsonObject)
        assertEquals(2, nextResult.radioTracks.size)
        assertEquals("MPLYt_LYRICS_99", nextResult.lyricsBrowseId)

        val lyricsRaw = """
        {
          "contents": {
            "sectionListRenderer": {
              "contents": [
                {
                  "musicDescriptionShelfRenderer": {
                    "description": { "runs": [{ "text": "Line 1\nLine 2\nLine 3" }] },
                    "footer": { "runs": [{ "text": "Source: Community" }] }
                  }
                }
              ]
            }
          }
        }
        """.trimIndent()

        val parsedLyrics = InnerTubeParser.parseLyrics(json.parseToJsonElement(lyricsRaw).jsonObject)
        assertNotNull(parsedLyrics)
        assertEquals("Line 1\nLine 2\nLine 3", parsedLyrics!!.first)
        assertEquals("Source: Community", parsedLyrics.second)
    }

    @Test
    fun durationAndThumbnailHelpers_workCorrectly() {
        assertEquals(225_000L, parseDurationTextToMs("3:45"))
        assertEquals(3_723_000L, parseDurationTextToMs("1:02:03"))
        assertEquals("3:45", formatDurationMs(225_000L))
        assertEquals("1:02:03", formatDurationMs(3_723_000L))
        assertEquals(
            "https://lh3.googleusercontent.com/xyz=w544-h544-l90-rj",
            normalizeThumbnailUrl("//lh3.googleusercontent.com/xyz=w1400-h1400", 544)
        )
    }
}
