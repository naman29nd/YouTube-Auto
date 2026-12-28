package com.example.youtubeauto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSearchRepositoryTest {
    @Test
    fun parsesHexEscapedMobileInitialDataVideosAndDeduplicates() {
        val sampleJson = """
            {
              "contents": {
                "sectionListRenderer": {
                  "contents": [
                    {
                      "videoWithContextRenderer": {
                        "videoId": "abcDEF12345",
                        "headline": {"runs": [{"text": "Car Review Video"}]},
                        "shortBylineText": {"runs": [{"text": "Naman Tech"}]},
                        "lengthText": {"runs": [{"text": "12:34"}]},
                        "shortViewCountText": {"runs": [{"text": "200K views"}]},
                        "publishedTimeText": {"runs": [{"text": "2 days ago"}]},
                        "thumbnail": {"thumbnails": [{"url": "//i.ytimg.com/vi/abcDEF12345/hqdefault.jpg"}]},
                        "channelThumbnail": {"thumbnails": [{"url": "https://yt3.ggpht.com/avatar=s48"}]}
                      }
                    },
                    {
                      "videoWithContextRenderer": {
                        "videoId": "abcDEF12345",
                        "headline": {"runs": [{"text": "Duplicate Entry"}]},
                        "shortBylineText": {"runs": [{"text": "Naman Tech"}]}
                      }
                    },
                    {
                      "videoRenderer": {
                        "videoId": "live1234567",
                        "title": {"simpleText": "Live Music Stream"},
                        "ownerText": {"runs": [{"text": "LoFi Radio"}]},
                        "badges": [{"metadataBadgeRenderer": {"label": "LIVE"}}],
                        "thumbnail": {"thumbnails": [{"url": "http://i.ytimg.com/vi/live1234567/hqdefault.jpg"}]}
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val hexEscaped = sampleJson
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("{", "\\x7b")
            .replace("}", "\\x7d")
            .replace("\"", "\\x22")
            .replace("\n", "\\n")
        val html = "<html><script>var ytInitialData = '$hexEscaped';</script></html>"

        val parsed = YouTubeSearchRepository.parseSearchResultsFromHtml(html)
        assertEquals(2, parsed.size)

        val first = parsed[0]
        assertEquals("abcDEF12345", first.videoId)
        assertEquals("Car Review Video", first.title)
        assertEquals("Naman Tech", first.channel)
        assertEquals("12:34", first.durationText)
        assertEquals("200K views · 2 days ago", first.viewAndAgeText)
        assertEquals("https://i.ytimg.com/vi/abcDEF12345/hqdefault.jpg", first.thumbnailUrl)
        assertEquals("https://yt3.ggpht.com/avatar=s48", first.channelAvatarUrl)
        assertFalse(first.isLive)

        val second = parsed[1]
        assertEquals("live1234567", second.videoId)
        assertEquals("LIVE", second.durationText)
        assertTrue(second.isLive)
        assertEquals("https://i.ytimg.com/vi/live1234567/hqdefault.jpg", second.thumbnailUrl)
    }

    @Test
    fun distinguishesDirectUrlsFromSearchQueries() {
        assertTrue(YouTubeSearchRepository.isDirectUrlInput("https://youtu.be/abcDEF12345"))
        assertTrue(YouTubeSearchRepository.isDirectUrlInput("m.youtube.com/watch?v=abcDEF12345"))
        assertFalse(YouTubeSearchRepository.isDirectUrlInput("Arijit Singh live"))
        assertFalse(YouTubeSearchRepository.isDirectUrlInput("Mr.Beast"))
        assertFalse(YouTubeSearchRepository.isDirectUrlInput("Dr.House"))
        assertFalse(YouTubeSearchRepository.isDirectUrlInput("GTA5.0"))

        assertTrue(YouTubeSearchRepository.isDirectVideoUrl("https://youtu.be/abcDEF12345"))
        assertTrue(YouTubeSearchRepository.isDirectVideoUrl("https://m.youtube.com/watch?v=abcDEF12345"))
        assertTrue(YouTubeSearchRepository.isDirectVideoUrl("https://m.youtube.com/shorts/abcDEF12345"))
        assertFalse(YouTubeSearchRepository.isDirectVideoUrl("https://m.youtube.com/results?search_query=music"))
    }

    @Test
    fun extractsContinuationTokenAndContinuationResponseVideos() {
        val initialJson = """
            {
              "contents": {
                "sectionListRenderer": {
                  "contents": [
                    {
                      "itemSectionRenderer": {
                        "contents": [
                          {
                            "videoWithContextRenderer": {
                              "videoId": "vidPageOne1",
                              "headline": {"runs": [{"text": "First Page Video"}]}
                            }
                          }
                        ]
                      }
                    },
                    {
                      "continuationItemRenderer": {
                        "continuationEndpoint": {
                          "continuationCommand": {
                            "token": "NEXT_PAGE_TOKEN_123"
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val html = "<html><script>var ytInitialData = $initialJson;</script></html>"
        assertEquals("NEXT_PAGE_TOKEN_123", YouTubeSearchRepository.extractContinuationTokenFromHtml(html))

        val contJson = org.json.JSONObject(
            """
            {
              "onResponseReceivedCommands": [
                {
                  "appendContinuationItemsAction": {
                    "continuationItems": [
                      {
                        "itemSectionRenderer": {
                          "contents": [
                            {
                              "videoWithContextRenderer": {
                                "videoId": "vidPageTwo2",
                                "headline": {"runs": [{"text": "Second Page Video"}]}
                              }
                            }
                          ]
                        }
                      },
                      {
                        "continuationItemRenderer": {
                          "continuationEndpoint": {
                            "continuationCommand": {
                              "token": "NEXT_PAGE_TOKEN_456"
                            }
                          }
                        }
                      }
                    ]
                  }
                }
              ]
            }
            """.trimIndent()
        )
        val parsedCont = YouTubeSearchRepository.extractPageFromJson(contJson, HashSet())
        assertEquals(1, parsedCont.videos.size)
        assertEquals("vidPageTwo2", parsedCont.videos[0].videoId)
        assertEquals("NEXT_PAGE_TOKEN_456", parsedCont.continuationToken)
    }

    @Test
    fun excludesShortsFromParsedSearchResults() {
        val mixedJson = """
            {
              "contents": {
                "sectionListRenderer": {
                  "contents": [
                    {
                      "itemSectionRenderer": {
                        "contents": [
                          {
                            "videoWithContextRenderer": {
                              "videoId": "shortReel11",
                              "headline": {"runs": [{"text": "Short With Reel Endpoint"}]},
                              "navigationEndpoint": {
                                "reelWatchEndpoint": {"videoId": "shortReel11"},
                                "commandMetadata": {"webCommandMetadata": {"url": "/shorts/shortReel11"}}
                              }
                            }
                          },
                          {
                            "videoWithContextRenderer": {
                              "videoId": "shortBadge2",
                              "headline": {"runs": [{"text": "Short With Overlay Style"}]},
                              "thumbnailOverlays": [
                                {"thumbnailOverlayTimeStatusRenderer": {"style": "SHORTS"}}
                              ]
                            }
                          },
                          {
                            "videoWithContextRenderer": {
                              "videoId": "normalVid33",
                              "headline": {"runs": [{"text": "Full Length Concert Video"}]},
                              "lengthText": {"runs": [{"text": "45:12"}]},
                              "navigationEndpoint": {
                                "watchEndpoint": {"videoId": "normalVid33"},
                                "commandMetadata": {"webCommandMetadata": {"url": "/watch?v=normalVid33"}}
                              },
                              "thumbnailOverlays": [
                                {"thumbnailOverlayTimeStatusRenderer": {"style": "DEFAULT"}}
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
        """.trimIndent()
        val html = "<html><script>var ytInitialData = $mixedJson;</script></html>"
        val parsed = YouTubeSearchRepository.parseSearchResultsFromHtml(html)
        assertEquals(1, parsed.size)
        assertEquals("normalVid33", parsed[0].videoId)
    }
}
