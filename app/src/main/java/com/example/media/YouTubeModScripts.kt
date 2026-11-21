package com.example.media

import android.net.Uri
import com.example.data.preferences.AppBackgroundPreset
import com.example.data.preferences.ModSettings
import org.json.JSONArray
import org.json.JSONObject

object YouTubeModScripts {

    fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        if (!host.contains("youtube.com") && !host.contains("youtu.be")) return null

        uri.getQueryParameter("v")?.takeIf { it.isNotBlank() }?.let { return it }

        val segments = uri.pathSegments
        if (host.contains("youtu.be") && segments.isNotEmpty()) {
            return segments.firstOrNull()?.takeIf { it.isNotBlank() }
        }
        val shortsIdx = segments.indexOf("shorts")
        if (shortsIdx >= 0 && shortsIdx + 1 < segments.size) {
            return segments[shortsIdx + 1].takeIf { it.isNotBlank() }
        }
        val embedIdx = segments.indexOf("embed")
        if (embedIdx >= 0 && embedIdx + 1 < segments.size) {
            return segments[embedIdx + 1].takeIf { it.isNotBlank() }
        }
        return null
    }

    fun formatCompactLong(value: Long): String {
        return when {
            value >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", value / 1_000_000.0)
            value >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", value / 1_000.0)
            else -> value.toString()
        }
    }

    fun buildModPatchScript(
        settings: ModSettings,
        sponsorSegments: List<SponsorSegment>,
        dislikeLabel: String?,
        backgroundPreset: AppBackgroundPreset = AppBackgroundPreset.OBSIDIAN
    ): String {
        val accentHex = String.format("#%06X", (0xFFFFFF and settings.modAccentHex.toInt()))
        val cssBuilder = StringBuilder()

        // Always fuse YouTube chrome so there is no duplicate topbar or duplicate bottom pivot bar
        cssBuilder.append(
            """
            ytm-mobile-topbar-renderer,
            .mobile-topbar-header,
            ytm-pivot-bar-renderer {
                display: none !important;
            }
            ytm-app {
                padding-top: 0 !important;
                padding-bottom: 0 !important;
            }
            .sticky-player #player-container-id,
            ytm-watch #player-container-id,
            #player-container-id {
                top: 0 !important;
            }
            ytm-chip-cloud-chip-renderer[aria-selected="true"] .chip-container,
            .chip-bar-contents ytm-chip-cloud-chip-renderer.selected {
                background-color: $accentHex !important;
                color: #FFFFFF !important;
                border-color: $accentHex !important;
            }
            ytm-chip-cloud-chip-renderer .chip-container {
                border-radius: 12px !important;
                backdrop-filter: blur(10px) !important;
            }
            .ytp-play-progress, .progress-bar-played, .ytp-swatch-background-color {
                background-color: $accentHex !important;
                box-shadow: 0 0 8px $accentHex !important;
            }
            .ytp-scrubber-button {
                background-color: $accentHex !important;
            }
            .youmod-inline-pill {
                display: inline-flex !important;
                align-items: center !important;
                gap: 5px !important;
                padding: 7px 12px !important;
                margin: 0 4px !important;
                border-radius: 20px !important;
                background: rgba(255, 255, 255, 0.10) !important;
                border: 1px solid $accentHex !important;
                color: ${if (backgroundPreset.isLight) "#14141B" else "#FFFFFF"} !important;
                font-size: 12px !important;
                font-weight: 700 !important;
                cursor: pointer !important;
                white-space: nowrap !important;
            }
            .youmod-inline-dot {
                width: 7px !important;
                height: 7px !important;
                border-radius: 50% !important;
                background: $accentHex !important;
                display: inline-block !important;
            }
            """.trimIndent()
        )

        if (settings.oledThemeEnabled) {
            when {
                backgroundPreset == AppBackgroundPreset.AMOLED -> {
                    cssBuilder.append(
                        """
                        html, body, ytm-app, ytm-watch, ytm-browse, ytm-search, ytm-section-list-renderer,
                        ytm-rich-grid-renderer, ytm-single-column-browse-results-renderer, #app {
                            background-color: #000000 !important;
                            background: #000000 !important;
                        }
                        ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-rich-item-renderer {
                            background-color: #0A0A0E !important;
                            border-radius: 16px !important;
                            margin: 8px 10px !important;
                            padding-bottom: 6px !important;
                        }
                        """.trimIndent()
                    )
                }
                backgroundPreset.isLight -> {
                    cssBuilder.append(
                        """
                        html, body, ytm-app, ytm-watch, ytm-browse, ytm-search, ytm-section-list-renderer,
                        ytm-rich-grid-renderer, ytm-single-column-browse-results-renderer, ytm-item-section-renderer,
                        ytm-feed-filter-chip-bar-renderer, #app {
                            background: transparent !important;
                            background-color: transparent !important;
                            color: #14141B !important;
                        }
                        ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-rich-item-renderer,
                        ytm-slim-video-information-renderer, ytm-slim-owner-renderer {
                            background-color: rgba(255, 255, 255, 0.76) !important;
                            backdrop-filter: blur(12px) !important;
                            border-radius: 16px !important;
                            margin: 8px 10px !important;
                        }
                        """.trimIndent()
                    )
                }
                else -> {
                    cssBuilder.append(
                        """
                        html, body, ytm-app, ytm-watch, ytm-browse, ytm-search, ytm-section-list-renderer,
                        ytm-rich-grid-renderer, ytm-single-column-browse-results-renderer,
                        ytm-item-section-renderer, ytm-feed-filter-chip-bar-renderer, #app {
                            background: transparent !important;
                            background-color: transparent !important;
                        }
                        ytm-video-with-context-renderer, ytm-compact-video-renderer, ytm-rich-item-renderer,
                        ytm-slim-video-information-renderer, ytm-slim-owner-renderer,
                        ytm-comments-entry-point-header-renderer {
                            background-color: rgba(14, 14, 22, 0.56) !important;
                            backdrop-filter: blur(12px) !important;
                            border: 1px solid rgba(255, 255, 255, 0.06) !important;
                            border-radius: 16px !important;
                            margin: 8px 10px !important;
                        }
                        ytm-thumbnail-cover, .video-thumbnail-container-large {
                            border-radius: 14px !important;
                            overflow: hidden !important;
                        }
                        """.trimIndent()
                    )
                }
            }
        }

        if (settings.adBlockEnabled) {
            cssBuilder.append(
                """
                ytm-promoted-sparkles-web-renderer,
                ytm-promoted-sparkles-text-search-renderer,
                ytm-ad-slot-renderer,
                ytm-companion-slot-renderer,
                ytm-promoted-video-renderer,
                ytm-statement-banner-renderer,
                ytm-mealbar-promo-renderer,
                .ad-showing .ytp-ad-module,
                .ytp-ad-overlay-container {
                    display: none !important;
                }
                """.trimIndent()
            )
        }

        if (settings.hideShortsEnabled) {
            cssBuilder.append(
                """
                ytm-reel-shelf-renderer,
                ytm-shorts-lockup-view-model,
                ytm-shorts-lockup-view-model-v2,
                ytm-rich-section-renderer:has(ytm-reel-shelf-renderer),
                a[href^="/shorts"] {
                    display: none !important;
                }
                """.trimIndent()
            )
        }

        if (settings.hideCommentsEnabled) {
            cssBuilder.append(
                """
                ytm-comments-entry-point-header-renderer,
                ytm-item-section-renderer[section-identifier="comments-entry-point"],
                ytm-comment-thread-renderer {
                    display: none !important;
                }
                """.trimIndent()
            )
        }

        if (settings.customCssPatch.isNotBlank()) {
            cssBuilder.append("\n").append(settings.customCssPatch)
        }

        val cssJson = JSONObject.quote(cssBuilder.toString())
        val accentJson = JSONObject.quote(accentHex)
        val segmentsArray = JSONArray().apply {
            sponsorSegments.forEach { seg ->
                put(
                    JSONObject().apply {
                        put("start", seg.startTimeSec)
                        put("end", seg.endTimeSec)
                        put("category", seg.category)
                    }
                )
            }
        }
        val dislikeJson = JSONObject.quote(dislikeLabel ?: "")

        return """
            (function() {
                try {
                    var styleId = 'youmod-css-layer';
                    var styleEl = document.getElementById(styleId);
                    if (!styleEl) {
                        styleEl = document.createElement('style');
                        styleEl.id = styleId;
                        (document.head || document.documentElement).appendChild(styleEl);
                    }
                    styleEl.textContent = $cssJson;

                    window.__youmodConfig = {
                        adBlock: ${settings.adBlockEnabled},
                        sponsorBlock: ${settings.sponsorBlockEnabled},
                        returnDislike: ${settings.returnDislikeEnabled},
                        hideShorts: ${settings.hideShortsEnabled},
                        forcedSpeed: ${settings.forcedSpeed},
                        accentHex: $accentJson,
                        dislikeLabel: $dislikeJson,
                        segments: $segmentsArray
                    };

                    function syncYouModDom() {
                        if (document.title && document.title.indexOf('YouTube') !== -1) {
                            document.title = document.title.replace(/YouTube/g, 'YouMod');
                        }
                        var cfg = window.__youmodConfig || {};

                        // Inject fused YouMod Speed & Quick-Mods pill directly inside YouTube's watch action bar!
                        var actionBar = document.querySelector('.slim-video-action-bar-actions, ytm-slim-video-action-bar-renderer .slim-video-scrollable-action-bar');
                        if (actionBar) {
                            var speedPill = actionBar.querySelector('.youmod-speed-pill');
                            if (!speedPill) {
                                speedPill = document.createElement('button');
                                speedPill.type = 'button';
                                speedPill.className = 'youmod-inline-pill youmod-speed-pill';
                                speedPill.onclick = function(ev) {
                                    ev.stopPropagation();
                                    if (window.StreamixBridge && window.StreamixBridge.onCycleSpeed) {
                                        window.StreamixBridge.onCycleSpeed();
                                    }
                                };
                                actionBar.appendChild(speedPill);
                            }
                            var speedText = (cfg.forcedSpeed || 1) + 'x';
                            speedPill.innerHTML = '<span class="youmod-inline-dot"></span><span>YouMod ' + speedText + '</span>';

                            var downloadPill = actionBar.querySelector('.youmod-download-pill');
                            if (!downloadPill) {
                                downloadPill = document.createElement('button');
                                downloadPill.type = 'button';
                                downloadPill.className = 'youmod-inline-pill youmod-download-pill';
                                downloadPill.innerHTML = '<span>&#11015; Offline</span>';
                                downloadPill.onclick = function(ev) {
                                    ev.stopPropagation();
                                    if (window.StreamixBridge && window.StreamixBridge.onRequestDownloadCurrentVideo) {
                                        window.StreamixBridge.onRequestDownloadCurrentVideo();
                                    }
                                };
                                actionBar.appendChild(downloadPill);
                            }

                            var modsPill = actionBar.querySelector('.youmod-open-mods-pill');
                            if (!modsPill) {
                                modsPill = document.createElement('button');
                                modsPill.type = 'button';
                                modsPill.className = 'youmod-inline-pill youmod-open-mods-pill';
                                modsPill.innerHTML = '<span>&#9881; Mods</span>';
                                modsPill.onclick = function(ev) {
                                    ev.stopPropagation();
                                    if (window.StreamixBridge && window.StreamixBridge.onOpenQuickMods) {
                                        window.StreamixBridge.onOpenQuickMods();
                                    }
                                };
                                actionBar.appendChild(modsPill);
                            }
                        }
                        if (!window.__youmodLastProfileSig) {
                            window.__youmodLastProfileSig = '';
                        }
                        try {
                            var isLoggedIn = false;
                            if (window.ytcfg && typeof window.ytcfg.get === 'function') {
                                isLoggedIn = !!window.ytcfg.get('LOGGED_IN');
                            }
                            if (!isLoggedIn && document.cookie && document.cookie.indexOf('LOGIN_INFO=') !== -1) {
                                isLoggedIn = true;
                            }

                            var avatarImg = document.querySelector(
                                'ytm-topbar-menu-button-renderer img, button[aria-label*="Account"] img, button[aria-label*="Cuenta"] img, ytm-active-account-header-renderer img, ytm-profile-card-renderer img, #avatar img'
                            );
                            var avatarUrl = (avatarImg && avatarImg.src && avatarImg.src.indexOf('http') === 0) ? avatarImg.src : '';
                            var accNameEl = document.querySelector('ytm-active-account-header-renderer .account-name, ytm-active-account-header-renderer yt-formatted-string');
                            var accHandleEl = document.querySelector('ytm-active-account-header-renderer .channel-handle');
                            var accName = (accNameEl && accNameEl.textContent) ? accNameEl.textContent.trim() : '';
                            var accHandle = (accHandleEl && accHandleEl.textContent) ? accHandleEl.textContent.trim() : '';
                            if (!accName && avatarImg && avatarImg.alt && avatarImg.alt.indexOf('Avatar') === -1) {
                                accName = avatarImg.alt.trim();
                            }

                            var chNodes = document.querySelectorAll('ytm-channel-list-sub-menu-avatar-renderer a, ytm-channel-renderer a[href*="/@"], ytm-channel-renderer a[href*="/channel/"]');
                            var channels = [];
                            var seenUrls = {};
                            chNodes.forEach(function(a) {
                                if (channels.length >= 20) return;
                                var href = a.getAttribute('href') || '';
                                if (!href) return;
                                var fullUrl = href.indexOf('http') === 0 ? href : ('https://m.youtube.com' + href);
                                if (seenUrls[fullUrl]) return;
                                var img = a.querySelector('img');
                                var title = (a.getAttribute('aria-label') || a.textContent || (img && img.alt) || '').trim();
                                if (!title) return;
                                seenUrls[fullUrl] = true;
                                channels.push({
                                    name: title,
                                    url: fullUrl,
                                    avatar: (img && img.src && img.src.indexOf('http') === 0) ? img.src : ''
                                });
                            });
                            var channelsJson = JSON.stringify(channels);
                            var profileSig = isLoggedIn + '|' + accName + '|' + accHandle + '|' + avatarUrl + '|' + channels.length;
                            if ((isLoggedIn || avatarUrl || accHandle || channels.length > 0) && profileSig !== window.__youmodLastProfileSig) {
                                window.__youmodLastProfileSig = profileSig;
                                if (window.StreamixBridge && window.StreamixBridge.onYouTubeAccountSync) {
                                    window.StreamixBridge.onYouTubeAccountSync(isLoggedIn, accName, accHandle, avatarUrl, channelsJson);
                                }
                            }
                        } catch (profErr) {}
                    }
                    syncYouModDom();

                    if (!window.__youmodInstalled) {
                        window.__youmodInstalled = true;
                        window.__youmodLastUrl = location.href;
                        window.__youmodLastSkippedKey = '';
                        window.__youmodLastAdTime = 0;

                        setInterval(function() {
                            try {
                                var cfg = window.__youmodConfig || {};
                                syncYouModDom();

                                if (location.href !== window.__youmodLastUrl) {
                                    window.__youmodLastUrl = location.href;
                                    window.__youmodLastSkippedKey = '';
                                    if (window.StreamixBridge && window.StreamixBridge.onUrlChanged) {
                                        window.StreamixBridge.onUrlChanged(location.href, document.title || '');
                                    }
                                }

                                var video = document.querySelector('video');
                                var player = document.querySelector('.html5-video-player, #movie_player');
                                var isAdPlaying = player && player.classList && player.classList.contains('ad-showing');

                                if (cfg.adBlock) {
                                    var skipBtns = document.querySelectorAll(
                                        '.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, button[aria-label*="Skip"]'
                                    );
                                    skipBtns.forEach(function(btn) {
                                        if (btn && typeof btn.click === 'function') {
                                            btn.click();
                                            var now = Date.now();
                                            if (now - window.__youmodLastAdTime > 1500) {
                                                window.__youmodLastAdTime = now;
                                                if (window.StreamixBridge) window.StreamixBridge.onAdSkipped();
                                            }
                                        }
                                    });

                                    if (isAdPlaying && video && video.duration && isFinite(video.duration)) {
                                        video.muted = true;
                                        if (video.currentTime < video.duration - 0.25) {
                                            video.currentTime = Math.max(0, video.duration - 0.15);
                                        }
                                        var now2 = Date.now();
                                        if (now2 - window.__youmodLastAdTime > 1500) {
                                            window.__youmodLastAdTime = now2;
                                            if (window.StreamixBridge) window.StreamixBridge.onAdSkipped();
                                        }
                                    } else if (video && !isAdPlaying && cfg.forcedSpeed && Math.abs(video.playbackRate - cfg.forcedSpeed) > 0.01) {
                                        video.playbackRate = cfg.forcedSpeed;
                                    }

                                    var promoNodes = document.querySelectorAll(
                                        'ytm-ad-slot-renderer:not([data-sxm]), ytm-promoted-sparkles-web-renderer:not([data-sxm]), ytm-promoted-video-renderer:not([data-sxm])'
                                    );
                                    if (promoNodes.length > 0) {
                                        promoNodes.forEach(function(n) { n.setAttribute('data-sxm', '1'); n.style.display = 'none'; });
                                        if (window.StreamixBridge) window.StreamixBridge.onPromosHidden(promoNodes.length);
                                    }
                                } else if (video && !isAdPlaying && cfg.forcedSpeed && Math.abs(video.playbackRate - cfg.forcedSpeed) > 0.01) {
                                    video.playbackRate = cfg.forcedSpeed;
                                }

                                if (cfg.sponsorBlock && video && !isAdPlaying && Array.isArray(cfg.segments)) {
                                    var t = video.currentTime || 0;
                                    for (var i = 0; i < cfg.segments.length; i++) {
                                        var seg = cfg.segments[i];
                                        if (t >= seg.start && t < seg.end - 0.35) {
                                            var key = seg.start + ':' + seg.end;
                                            if (window.__youmodLastSkippedKey !== key) {
                                                window.__youmodLastSkippedKey = key;
                                                video.currentTime = seg.end;
                                                if (window.StreamixBridge) {
                                                    window.StreamixBridge.onSponsorSkipped(seg.category || 'sponsor');
                                                }
                                            }
                                            break;
                                        }
                                    }
                                }

                                if (cfg.returnDislike && cfg.dislikeLabel) {
                                    var dislikeBtn = document.querySelector(
                                        'dislike-button-view-model button, button[aria-label*="Dislike"], button[aria-label*="No me gusta"]'
                                    );
                                    if (dislikeBtn) {
                                        var badge = dislikeBtn.querySelector('.youmod-dislike-count');
                                        if (!badge) {
                                            badge = document.createElement('span');
                                            badge.className = 'youmod-dislike-count';
                                            badge.style.marginLeft = '6px';
                                            badge.style.fontSize = '12px';
                                            badge.style.fontWeight = '600';
                                            badge.style.opacity = '0.92';
                                            dislikeBtn.appendChild(badge);
                                        }
                                        if (badge.textContent !== cfg.dislikeLabel) {
                                            badge.textContent = cfg.dislikeLabel;
                                        }
                                    }
                                }
                            } catch (innerErr) {}
                        }, 450);
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    fun buildActiveAccountSyncScript(): String = """
        (async function() {
            function extractInitialData(html) {
                try {
                    var marker = 'var ytInitialData = ';
                    var idx = html.indexOf(marker);
                    if (idx === -1) {
                        marker = 'window["ytInitialData"] = ';
                        idx = html.indexOf(marker);
                    }
                    if (idx === -1) return null;
                    var start = html.indexOf('{', idx);
                    if (start === -1) return null;
                    var depth = 0;
                    var inStr = false;
                    var esc = false;
                    for (var i = start; i < html.length; i++) {
                        var ch = html[i];
                        if (esc) { esc = false; continue; }
                        if (ch === '\\' && inStr) { esc = true; continue; }
                        if (ch === '"') { inStr = !inStr; continue; }
                        if (!inStr) {
                            if (ch === '{') depth++;
                            else if (ch === '}') {
                                depth--;
                                if (depth === 0) {
                                    return JSON.parse(html.slice(start, i + 1));
                                }
                            }
                        }
                    }
                } catch (e) {}
                return null;
            }

            function pickText(obj) {
                if (!obj) return '';
                if (typeof obj === 'string') return obj;
                if (obj.simpleText) return obj.simpleText;
                if (obj.content) return obj.content;
                if (Array.isArray(obj.runs)) {
                    return obj.runs.map(function(r) { return r.text || ''; }).join('');
                }
                return '';
            }

            function findProfileFromData(root, out) {
                if (!root || typeof root !== 'object') return;
                if (root.activeAccountHeaderRenderer) {
                    var h = root.activeAccountHeaderRenderer;
                    var n = pickText(h.accountName);
                    var hd = pickText(h.channelHandle);
                    var thumbs = h.accountPhoto && h.accountPhoto.thumbnails;
                    if (n && !out.name) out.name = n;
                    if (hd && !out.handle) out.handle = hd;
                    if (Array.isArray(thumbs) && thumbs.length > 0 && !out.avatar) {
                        out.avatar = thumbs[thumbs.length - 1].url || '';
                    }
                }
                if (root.accountItemRenderer) {
                    var a = root.accountItemRenderer;
                    if (a.isSelected) {
                        var an = pickText(a.accountName);
                        var ah = pickText(a.accountByline);
                        var at = a.accountPhoto && a.accountPhoto.thumbnails;
                        if (an && !out.name) out.name = an;
                        if (ah && ah.indexOf('@') !== -1 && !out.handle) out.handle = ah;
                        if (Array.isArray(at) && at.length > 0 && !out.avatar) {
                            out.avatar = at[at.length - 1].url || '';
                        }
                    }
                }
                if (root.channelListSubMenuAvatarRenderer) {
                    var s = root.channelListSubMenuAvatarRenderer;
                    var title = (s.accessibility && s.accessibility.accessibilityData && s.accessibility.accessibilityData.label) || '';
                    var urlPath = s.navigationEndpoint && s.navigationEndpoint.browseEndpoint && s.navigationEndpoint.browseEndpoint.canonicalBaseUrl;
                    var st = s.thumbnail && s.thumbnail.thumbnails;
                    if (title && urlPath) {
                        out.channels.push({
                            name: title,
                            url: urlPath.indexOf('http') === 0 ? urlPath : ('https://m.youtube.com' + urlPath),
                            avatar: (Array.isArray(st) && st.length > 0) ? (st[st.length - 1].url || '') : ''
                        });
                    }
                }
                if (root.channelRenderer) {
                    var cr = root.channelRenderer;
                    var cn = pickText(cr.title);
                    var curl = cr.navigationEndpoint && cr.navigationEndpoint.browseEndpoint && cr.navigationEndpoint.browseEndpoint.canonicalBaseUrl;
                    var ct = cr.thumbnail && cr.thumbnail.thumbnails;
                    if (cn && curl) {
                        out.channels.push({
                            name: cn,
                            url: curl.indexOf('http') === 0 ? curl : ('https://m.youtube.com' + curl),
                            avatar: (Array.isArray(ct) && ct.length > 0) ? (ct[ct.length - 1].url || '') : ''
                        });
                    }
                }
                if (Array.isArray(root)) {
                    for (var i = 0; i < root.length; i++) findProfileFromData(root[i], out);
                } else {
                    var keys = Object.keys(root);
                    for (var k = 0; k < keys.length; k++) findProfileFromData(root[keys[k]], out);
                }
            }

            try {
                var loggedIn = (window.ytcfg && typeof window.ytcfg.get === 'function') ? !!window.ytcfg.get('LOGGED_IN') : false;
                if (!loggedIn && document.cookie && document.cookie.indexOf('LOGIN_INFO=') !== -1) {
                    loggedIn = true;
                }
                var out = { name: '', handle: '', avatar: '', channels: [] };

                var avatarImg = document.querySelector(
                    'ytm-topbar-menu-button-renderer img, button[aria-label*="Account"] img, button[aria-label*="Cuenta"] img, ytm-active-account-header-renderer img'
                );
                if (avatarImg && avatarImg.src && avatarImg.src.indexOf('http') === 0) {
                    out.avatar = avatarImg.src;
                }

                try {
                    var resYou = await fetch('https://m.youtube.com/feed/you', { credentials: 'include' });
                    if (resYou && resYou.ok) {
                        var htmlYou = await resYou.text();
                        if (htmlYou.indexOf('"LOGGED_IN":true') !== -1 || htmlYou.indexOf("'LOGGED_IN':true") !== -1) {
                            loggedIn = true;
                        }
                        var dataYou = extractInitialData(htmlYou);
                        if (dataYou) findProfileFromData(dataYou, out);
                    }
                } catch (e1) {}

                if (loggedIn && out.channels.length === 0) {
                    try {
                        var resCh = await fetch('https://m.youtube.com/feed/channels', { credentials: 'include' });
                        if (resCh && resCh.ok) {
                            var htmlCh = await resCh.text();
                            var dataCh = extractInitialData(htmlCh);
                            if (dataCh) findProfileFromData(dataCh, out);
                        }
                    } catch (e2) {}
                }

                var uniqueChannels = [];
                var seen = {};
                out.channels.forEach(function(ch) {
                    if (ch.url && !seen[ch.url] && uniqueChannels.length < 24) {
                        seen[ch.url] = true;
                        uniqueChannels.push(ch);
                    }
                });

                if (window.StreamixBridge && window.StreamixBridge.onYouTubeAccountSyncResult) {
                    window.StreamixBridge.onYouTubeAccountSyncResult(
                        loggedIn,
                        out.name || '',
                        out.handle || '',
                        out.avatar || '',
                        JSON.stringify(uniqueChannels)
                    );
                }
            } catch (err) {
                if (window.StreamixBridge && window.StreamixBridge.onYouTubeAccountSyncResult) {
                    window.StreamixBridge.onYouTubeAccountSyncResult(false, '', '', '', '[]');
                }
            }
        })();
    """.trimIndent()

    fun buildExtractCurrentVideoScript(): String = """
        (function() {
            try {
                var pr = window.ytInitialPlayerResponse
                    || (window.ytplayer && window.ytplayer.config && window.ytplayer.config.args && window.ytplayer.config.args.raw_player_response)
                    || null;
                var details = (pr && pr.videoDetails) ? pr.videoDetails : {};
                var streaming = (pr && pr.streamingData) ? pr.streamingData : {};
                var video = document.querySelector('video');
                var videoSrc = (video && (video.currentSrc || video.src)) ? (video.currentSrc || video.src) : '';
                if (videoSrc.indexOf('blob:') === 0) videoSrc = '';

                var formats = [];
                if (Array.isArray(streaming.formats)) {
                    streaming.formats.forEach(function(f) {
                        if (f && f.url) formats.push(f);
                    });
                }
                var adaptiveFormats = [];
                if (Array.isArray(streaming.adaptiveFormats)) {
                    streaming.adaptiveFormats.forEach(function(f) {
                        if (f && f.url) adaptiveFormats.push(f);
                    });
                }

                var payload = {
                    videoId: details.videoId || '',
                    title: details.title || (document.title || '').replace(' - YouMod', '').replace(' - YouTube', '').trim(),
                    author: details.author || '',
                    lengthSeconds: details.lengthSeconds ? String(details.lengthSeconds) : '',
                    shortDescription: details.shortDescription || '',
                    videoSrc: videoSrc,
                    formats: formats,
                    adaptiveFormats: adaptiveFormats
                };
                if (window.StreamixBridge && window.StreamixBridge.onVideoDownloadInfoExtracted) {
                    window.StreamixBridge.onVideoDownloadInfoExtracted(JSON.stringify(payload));
                }
            } catch (e) {
                if (window.StreamixBridge && window.StreamixBridge.onVideoDownloadInfoExtracted) {
                    window.StreamixBridge.onVideoDownloadInfoExtracted('{}');
                }
            }
        })();
    """.trimIndent()
}
