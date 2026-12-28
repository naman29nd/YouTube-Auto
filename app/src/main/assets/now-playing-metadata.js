// Inserted into the car WebView playback poll.
function readNowPlayingMetadata(videoId, player, duration) {
    function text(node) {
        return node ? (node.innerText || node.getAttribute('content') || '').replace(/\s+/g, ' ').trim() : '';
    }

    function clean(value) {
        return typeof value === 'string' ? value.replace(/\s+/g, ' ').trim() : '';
    }

    function imageUrl(value) {
        try {
            var url = new URL(value, document.baseURI);
            return value && url.protocol === 'https:' &&
                /^yt3(?:-hd)?\.(?:ggpht\.com|googleusercontent\.com)$/.test(url.hostname) ? url.href : '';
        } catch (error) {
            return '';
        }
    }

    function getPlayerResponse() {
        var response;
        try {
            if (player && typeof player.getPlayerResponse === 'function') {
                response = player.getPlayerResponse();
                if (typeof response === 'string') response = JSON.parse(response);
                if (response && response.videoDetails && response.videoDetails.videoId === videoId) {
                    return response;
                }
            }
        } catch (error) {
            // The page can replace the player during navigation.
        }
        response = window.ytInitialPlayerResponse;
        return response && response.videoDetails && response.videoDetails.videoId === videoId ? response : {};
    }

    function decodeJsSingleQuoted(src, quoteIdx) {
        var out = [];
        var i = quoteIdx + 1;
        while (i < src.length) {
            var ch = src[i++];
            if (ch === "'") return out.join('');
            if (ch !== '\\') {
                out.push(ch);
                continue;
            }
            var esc = src[i++];
            if (esc === 'x') {
                out.push(String.fromCharCode(parseInt(src.slice(i, i + 2), 16)));
                i += 2;
            } else if (esc === 'u') {
                if (src[i] === '{') {
                    var end = src.indexOf('}', i + 1);
                    if (end === -1) return null;
                    out.push(String.fromCodePoint(parseInt(src.slice(i + 1, end), 16)));
                    i = end + 1;
                } else {
                    out.push(String.fromCharCode(parseInt(src.slice(i, i + 4), 16)));
                    i += 4;
                }
            } else if (esc === 'n') out.push('\n');
            else if (esc === 'r') out.push('\r');
            else if (esc === 't') out.push('\t');
            else if (esc === 'b') out.push('\b');
            else if (esc === 'f') out.push('\f');
            else if (esc === '0') out.push('\0');
            else out.push(esc);
        }
        return null;
    }

    function extractBalancedJson(src, startIdx) {
        var depth = 0;
        var inString = false;
        var escaped = false;
        for (var i = startIdx; i < src.length; i++) {
            var ch = src[i];
            if (inString) {
                if (escaped) escaped = false;
                else if (ch === '\\') escaped = true;
                else if (ch === '"') inString = false;
            } else if (ch === '"') {
                inString = true;
            } else if (ch === '{') {
                depth++;
            } else if (ch === '}') {
                depth--;
                if (depth === 0) return src.slice(startIdx, i + 1);
            }
        }
        return null;
    }

    function extractAssignedJson(html, varName) {
        var pattern = new RegExp('(?:var\\s+|window\\[[\"\'])' + varName + '(?:[\"\']\\])?\\s*=\\s*', 'g');
        var match;
        while ((match = pattern.exec(html)) !== null) {
            var pos = match.index + match[0].length;
            while (pos < html.length && /\s/.test(html[pos])) pos++;
            try {
                if (html[pos] === "'") {
                    var decoded = decodeJsSingleQuoted(html, pos);
                    if (decoded) return JSON.parse(decoded);
                } else if (html[pos] === '{') {
                    var block = extractBalancedJson(html, pos);
                    if (block) return JSON.parse(block);
                }
            } catch (error) { /* Ignore partial or non-JSON initializers. */ }
        }
        return null;
    }

    function findOwnerImage(data, channelId) {
        if (!data) return '';
        var pending = [data];
        for (var index = 0; index < pending.length && index < 4500; index++) {
            var item = pending[index];
            if (!item || typeof item !== 'object') continue;
            var owner = item.videoOwnerRenderer || item.slimOwnerRenderer;
            if (owner) {
                var endpoint = owner.navigationEndpoint || owner.endpoint || {};
                var ownerChannel = endpoint.browseEndpoint && endpoint.browseEndpoint.browseId;
                var thumbnail = owner.thumbnail || owner.channelThumbnail;
                var thumbnails = thumbnail && thumbnail.thumbnails;
                if ((!channelId || ownerChannel === channelId) && thumbnails && thumbnails.length) {
                    var avatar = imageUrl(thumbnails[thumbnails.length - 1].url);
                    if (avatar) return avatar;
                }
            }
            var meta = item.channelMetadataRenderer || item.c4TabbedHeaderRenderer;
            if (meta && (!channelId || !meta.externalId || meta.externalId === channelId)) {
                var metaThumbs = meta.avatar && meta.avatar.thumbnails;
                if (metaThumbs && metaThumbs.length) {
                    var metaAvatar = imageUrl(metaThumbs[metaThumbs.length - 1].url);
                    if (metaAvatar) return metaAvatar;
                }
            }
            Object.keys(item).forEach(function(key) {
                var child = item[key];
                if (child && typeof child === 'object' && pending.length < 4500) pending.push(child);
            });
        }
        return '';
    }

    function matchingPageId() {
        var tag = document.querySelector('meta[itemprop="videoId"]');
        if (tag) return text(tag);
        var canonical = document.querySelector('link[rel="canonical"]');
        if (!canonical || !canonical.href) return '';
        try {
            var url = new URL(canonical.href);
            var path = url.pathname.match(/^\/(?:shorts|live|embed)\/([^/]+)/);
            return url.searchParams.get('v') || (path ? path[1] : '');
        } catch (error) {
            return '';
        }
    }

    function channelPageAvatar(channelId) {
        if (typeof window.fetch !== 'function' || !/^UC[A-Za-z0-9_-]{22}$/.test(channelId) ||
            !/^https:\/\/(?:m\.|www\.)?youtube\.com$/.test(window.location.origin)) return '';
        var cache = window.__ytAutoChannelAvatars ||
            (window.__ytAutoChannelAvatars = new Map());
        var cached = cache.get(channelId);
        if (cached && (cached.url || Date.now() < cached.retryAfter)) return cached.url;
        if (cache.size >= 24) cache.delete(cache.keys().next().value);

        var result = {url: '', retryAfter: Date.now() + 60000};
        cache.set(channelId, result);
        window.fetch('/channel/' + channelId, {credentials: 'same-origin'})
            .then(function(response) {
                return response.ok ? response.text() : '';
            })
            .then(function(html) {
                if (!html) return;
                var channelData = extractAssignedJson(html, 'ytInitialData');
                result.url = findOwnerImage(channelData, channelId);
                if (result.url) return;
                var tags = html.match(/<(?:meta|link)\b[^>]*>/gi) || [];
                for (var i = 0; i < tags.length; i++) {
                    var tag = tags[i];
                    if (!/(?:property|name|rel)\s*=\s*["'](?:og:image|twitter:image|image_src)["']/i.test(tag)) continue;
                    var attr = tag.match(/(?:content|href)\s*=\s*["']([^"']+)["']/i);
                    var rawUrl = attr ? attr[1]
                        .replace(/&amp;/gi, '&')
                        .replace(/&#38;/g, '&')
                        .replace(/&quot;/gi, '"')
                        .replace(/&#39;/g, "'") : '';
                    result.url = imageUrl(rawUrl);
                    if (result.url) break;
                }
            })
            .catch(function() {
                // Keep the initial as a placeholder and retry after the cooldown.
            });
        return '';
    }

    function formatViews(value, compact) {
        if (value === undefined || value === '' || !/^\d+$/.test(String(value))) return '';
        var views = Number(value);
        var suffix = views === 1 ? ' view' : ' views';
        if (!compact || views < 1000) return views.toLocaleString('en-IN') + suffix;
        var units = [[10000000, 'crore'], [100000, 'lakh'], [1000, 'thousand']];
        for (var i = 0; i < units.length; i++) {
            var unit = units[i];
            if (views >= unit[0]) {
                var amount = Math.round(views / unit[0] * 10) / 10;
                if (i > 0 && amount >= units[i - 1][0] / unit[0]) {
                    return '1 ' + units[i - 1][1] + suffix;
                }
                return amount + ' ' + unit[1] + suffix;
            }
        }
        return '';
    }

    function formatDate(value, relative) {
        var match = clean(value).match(/^(\d{4})-(\d{2})-(\d{2})(?:$|T)/);
        if (!match) return '';
        var date = new Date(match[1] + '-' + match[2] + '-' + match[3] + 'T00:00:00Z');
        if (isNaN(date.getTime())) return '';
        if (!relative) return date.toLocaleDateString('en-IN', {
            day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC'
        });

        var now = new Date();
        var today = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
        var days = Math.floor((today - date.getTime()) / 86400000);
        if (days < 0) return '';
        if (days === 0) return 'Today';

        var months = (now.getFullYear() - date.getUTCFullYear()) * 12 + now.getMonth() - date.getUTCMonth();
        var lastDayOfMonth = new Date(now.getFullYear(), now.getMonth() + 1, 0).getDate();
        if (now.getDate() < Math.min(date.getUTCDate(), lastDayOfMonth)) months--;
        var amount = months >= 12 ? Math.floor(months / 12) : months > 0 ? months : days;
        var unit = months >= 12 ? 'year' : months > 0 ? 'month' : 'day';
        return amount + ' ' + unit + (amount === 1 ? '' : 's') + ' ago';
    }

    var response = getPlayerResponse();
    var details = response.videoDetails || {};
    var microformat = response.microformat && response.microformat.playerMicroformatRenderer || {};
    var pageId = matchingPageId();
    var domMatches = !pageId || pageId === videoId;
    var owner = domMatches && document.querySelector(
        'ytm-slim-video-metadata-section-renderer, ytm-slim-owner-renderer, ytm-video-owner-renderer, ytd-video-owner-renderer, .slim-owner-icon-and-title'
    );
    var channel = clean(details.author) || clean(microformat.ownerChannelName);
    var ownerName = owner && text(owner.querySelector('#channel-name, .slim-owner-channel-name, .slim-owner-title, .ytm-slim-owner-renderer-title, .ytm-channel-name, .name, ytm-channel-name'));
    if (!channel) channel = ownerName || '';
    var ownerLink = owner && owner.querySelector('a[href*="/channel/"]');
    var channelMatch = ownerLink && ownerLink.href.match(/\/channel\/(UC[A-Za-z0-9_-]{22})(?:[/?#]|$)/);
    var channelId = details.channelId || microformat.externalChannelId || (channelMatch ? channelMatch[1] : '');
    var wrongOwner = channelId && channelMatch && channelMatch[1] !== channelId;
    var avatar = owner && !wrongOwner &&
        (owner.querySelector('a.slim-video-owner-icon img, .slim-profile-icon img') ||
            ((!ownerName || ownerName === channel) &&
                owner.querySelector('#avatar img, a.slim-owner-profile-link img, ytm-channel-thumbnail-renderer img, yt-img-shadow img, img')));
    var avatarUrl = avatar && (imageUrl(avatar.currentSrc) || imageUrl(avatar.getAttribute('src')) ||
        imageUrl(avatar.getAttribute('data-src')) || imageUrl(avatar.getAttribute('data-thumb')));
    if (!avatarUrl && channelId) {
        var cached = window.__ytAutoOwnerImage;
        if (!cached || cached.data !== window.ytInitialData || cached.channelId !== channelId) {
            cached = {
                data: window.ytInitialData,
                channelId: channelId,
                url: findOwnerImage(window.ytInitialData, channelId)
            };
            window.__ytAutoOwnerImage = cached;
        }
        avatarUrl = cached.url || channelPageAvatar(channelId);
    }

    var views = details.viewCount || microformat.viewCount;
    var date = microformat.publishDate || microformat.uploadDate;
    if (pageId === videoId) {
        views = views || text(document.querySelector('meta[itemprop="interactionCount"]'));
        date = date || text(document.querySelector('meta[itemprop="datePublished"], meta[itemprop="uploadDate"]'));
    }
    var pageSubtitle = domMatches ? text(document.querySelector(
        '.slim-video-metadata-subtitle, ytm-slim-video-information-renderer .secondary-text, .ytm-slim-video-metadata-subtitle'
    )) : '';
    var shortViews = formatViews(views, true);
    var age = formatDate(date, true);
    if (!shortViews && pageSubtitle) {
        var viewMatch = pageSubtitle.match(/([\d,.]+)\s*(thousand|lakh|crore|[KMB])?\s+views?\b/i);
        if (viewMatch) {
            var multiplier = {
                k: 1000, m: 1000000, b: 1000000000, thousand: 1000, lakh: 100000, crore: 10000000
            };
            var unit = (viewMatch[2] || '').toLowerCase();
            shortViews = formatViews(Math.round(Number(viewMatch[1].replace(/,/g, '')) * (multiplier[unit] || 1)), true);
        }
    }
    if (!age && pageSubtitle) {
        var ageMatch = pageSubtitle.match(/\b\d+\s+(?:seconds?|minutes?|hours?|days?|weeks?|months?|years?)\s+ago\b/i);
        age = ageMatch ? ageMatch[0] : '';
    }
    var subtitle = [formatViews(views, false), formatDate(date, false)].filter(Boolean).join(' · ');
    var summary = [shortViews, age].filter(Boolean).join(' · ');

    return {
        channel: channel, avatarUrl: avatarUrl || '', subtitle: subtitle || pageSubtitle, summary: summary,
        chapters: readVideoChapters(videoId, response, window.ytInitialData, pageId, duration, extractAssignedJson)
    };
}

// Read YouTube chapter markers or the timestamp list in the active video description.
function readVideoChapters(videoId, response, data, pageId, duration, extractAssignedJson) {
    function timestamp(text) {
        if (!/^\d{1,3}(?::\d{2}){1,2}$/.test(text)) return NaN;
        return text.split(':').reduce(function(seconds, part) {
            return seconds * 60 + Number(part);
        }, 0);
    }

    function label(value) {
        if (!value) return '';
        return typeof value === 'string' ? value : value.simpleText || value.content ||
            (value.runs || []).map(function(run) { return run.text || ''; }).join('');
    }

    function normalize(entries, maxDuration) {
        var limit = arguments.length >= 2 ? maxDuration : effectiveDuration;
        var seen = new Set();
        return entries.filter(function(entry) {
            if (!entry || !entry.title || !Number.isFinite(entry.startSeconds) ||
                entry.startSeconds < 0 || entry.startSeconds >= limit || seen.has(entry.startSeconds)) return false;
            seen.add(entry.startSeconds);
            return true;
        }).sort(function(a, b) { return a.startSeconds - b.startSeconds; });
    }

    function directMarkers(watch) {
        var list = [];
        var playerBar = watch && watch.playerOverlays && watch.playerOverlays.playerOverlayRenderer &&
            watch.playerOverlays.playerOverlayRenderer.decoratedPlayerBarRenderer &&
            watch.playerOverlays.playerOverlayRenderer.decoratedPlayerBarRenderer.decoratedPlayerBarRenderer &&
            watch.playerOverlays.playerOverlayRenderer.decoratedPlayerBarRenderer.decoratedPlayerBarRenderer.playerBar;
        var markersMap = playerBar && playerBar.multiMarkersPlayerBarRenderer && playerBar.multiMarkersPlayerBarRenderer.markersMap;
        if (Array.isArray(markersMap)) {
            markersMap.forEach(function(entry) {
                var chapters = entry && entry.value && entry.value.chapters;
                if (!Array.isArray(chapters)) return;
                chapters.forEach(function(item) {
                    var chapter = item && item.chapterRenderer;
                    if (chapter) {
                        list.push({title: label(chapter.title).trim(), startSeconds: Number(chapter.timeRangeStartMillis) / 1000});
                    }
                });
            });
        }
        if (list.length) return normalize(list);
        var panels = watch && watch.engagementPanels;
        if (Array.isArray(panels)) {
            panels.forEach(function(panel) {
                var renderer = panel && panel.engagementPanelSectionListRenderer;
                var items = renderer && renderer.content && renderer.content.macroMarkersListRenderer &&
                    renderer.content.macroMarkersListRenderer.contents;
                if (!Array.isArray(items)) return;
                items.forEach(function(item) {
                    var marker = item && item.macroMarkersListItemRenderer;
                    if (!marker) return;
                    var endpoint = (marker.onTap || marker.navigationEndpoint || {}).watchEndpoint || {};
                    if (!endpoint.videoId || endpoint.videoId === videoId) {
                        var seconds = endpoint.startTimeSeconds;
                        list.push({
                            title: label(marker.title).trim(),
                            startSeconds: seconds == null ? timestamp(label(marker.timeDescription)) : Number(seconds)
                        });
                    }
                });
            });
        }
        return normalize(list);
    }

    function findMarkers(root) {
        var pending = root ? [root] : [];
        var list = [];
        for (var index = 0; index < pending.length && index < 4500; index++) {
            var item = pending[index];
            if (item.chapterRenderer) {
                var chapter = item.chapterRenderer;
                list.push({title: label(chapter.title).trim(), startSeconds: Number(chapter.timeRangeStartMillis) / 1000});
            } else if (item.macroMarkersListItemRenderer) {
                var marker = item.macroMarkersListItemRenderer;
                var endpoint = (marker.onTap || marker.navigationEndpoint || {}).watchEndpoint || {};
                if (!endpoint.videoId || endpoint.videoId === videoId) {
                    var seconds = endpoint.startTimeSeconds;
                    list.push({
                        title: label(marker.title).trim(),
                        startSeconds: seconds == null ? timestamp(label(marker.timeDescription)) : Number(seconds)
                    });
                }
            }
            Object.keys(item).forEach(function(key) {
                var child = item[key];
                if (child && typeof child === 'object' && pending.length < 4500) pending.push(child);
            });
        }
        return normalize(list);
    }

    var effectiveDuration = Number(duration) || 0;
    var responseDetails = response && response.videoDetails;
    if (responseDetails && responseDetails.videoId === videoId) {
        var metaSeconds = Number(responseDetails.lengthSeconds);
        if (Number.isFinite(metaSeconds) && metaSeconds > effectiveDuration) {
            effectiveDuration = metaSeconds;
        }
    }
    if (!Number.isFinite(effectiveDuration) || effectiveDuration <= 0) return [];
    var cached = window.__ytAutoVideoChapters;
    if (cached && cached.videoId === videoId && cached.duration === effectiveDuration && cached.data === data) {
        return cached.chapters;
    }

    function pageMarkers(watch, knownPageId) {
        if (!watch) return [];
        var endpoint = watch.currentVideoEndpoint && watch.currentVideoEndpoint.watchEndpoint;
        if ((endpoint && endpoint.videoId || knownPageId) !== videoId) return [];
        var direct = directMarkers(watch);
        if (direct.length) return direct;
        var overlays = findMarkers(watch.playerOverlays);
        return overlays.length ? overlays : findMarkers(watch.engagementPanels);
    }

    function descriptionMarkers(description, maxDuration) {
        var result = normalize((description || '').split(/\r?\n/).map(function(line) {
            var match = line.match(/^\s*(?:[-*•]\s*)?[[(]?(\d{1,3}(?::\d{2}){1,2})[)\]]?(?:\s*[-–—|:]\s*|\s+)(\S.*)$/);
            if (match) return {title: match[2].trim(), startSeconds: timestamp(match[1])};
            match = line.match(/^\s*(.+?)\s+(?:[-–—|]\s*)?[[(]?(\d{1,3}(?::\d{2}){1,2})[)\]]?\s*$/);
            return match && {title: match[1].trim(), startSeconds: timestamp(match[2])};
        }), arguments.length >= 2 ? maxDuration : effectiveDuration);
        return result.length >= 2 ? result : [];
    }

    // A mobile watch page can replace its player without refreshing ytInitialData.
    // Load the current video's watch document once when local sources are incomplete.
    function chaptersFromWatchPage() {
        if (!window.fetch || !window.location ||
            !/^https:\/\/(?:(?:m|www)\.)?youtube\.com$/.test(window.location.origin) ||
            !/^[A-Za-z0-9_-]{11}$/.test(videoId)) return [];
        var lookup = window.__ytAutoWatchChapters;
        if (lookup && lookup.id === videoId && Date.now() < lookup.retryAfter) return lookup.chapters;
        lookup = {id: videoId, chapters: [], retryAfter: Infinity};
        window.__ytAutoWatchChapters = lookup;
        window.fetch('/watch?v=' + encodeURIComponent(videoId), {credentials: 'same-origin'})
            .then(function(result) {
                if (!result.ok) throw new Error('Watch page unavailable');
                return result.text();
            }).then(function(html) {
                var watch = extractAssignedJson(html, 'ytInitialData');
                var playerData = extractAssignedJson(html, 'ytInitialPlayerResponse');
                var details = playerData && playerData.videoDetails;
                var targetDuration = Math.max(effectiveDuration, Number(details && details.lengthSeconds) || 0);
                if (targetDuration > effectiveDuration) effectiveDuration = targetDuration;
                lookup.chapters = pageMarkers(watch, details && details.videoId);
                if (!lookup.chapters.length && details && details.videoId === videoId) {
                    lookup.chapters = descriptionMarkers(details.shortDescription, effectiveDuration);
                }
                lookup.retryAfter = Date.now() + 300000;
            }).catch(function() { lookup.retryAfter = Date.now() + 60000; });
        return lookup.chapters;
    }

    var initialDetails = window.ytInitialPlayerResponse && window.ytInitialPlayerResponse.videoDetails;
    var chapters = findMarkers(response.playerOverlays);
    if (!chapters.length) chapters = pageMarkers(data, initialDetails && initialDetails.videoId);
    if (!chapters.length && pageId === videoId) {
        var rows = document.querySelectorAll('ytm-macro-markers-list-item-renderer, ytd-macro-markers-list-item-renderer');
        chapters = normalize(Array.prototype.map.call(rows, function(row) {
            var title = row.querySelector('#title, [id="title"], [class*="macro-markers-list-item-title"]');
            var time = row.querySelector('#time, [id="time-description"], [class*="macro-markers-list-item-time"]');
            return {title: title ? title.textContent.trim() : '', startSeconds: timestamp(time ? time.textContent.trim() : '')};
        }));
    }
    if (!chapters.length) {
        chapters = descriptionMarkers((response.videoDetails || {}).shortDescription);
    }
    if (!chapters.length && pageId === videoId && document.querySelector) {
        var description = document.querySelector(
            'ytm-expandable-video-description-body-renderer, ytd-text-inline-expander#description-inline-expander, #description-inline-expander'
        );
        if (description) chapters = descriptionMarkers(description.innerText);
    }
    if (!chapters.length) chapters = chaptersFromWatchPage();
    if (chapters.length) {
        window.__ytAutoVideoChapters = {videoId: videoId, duration: effectiveDuration, data: data, chapters: chapters};
    }
    return chapters;
}
