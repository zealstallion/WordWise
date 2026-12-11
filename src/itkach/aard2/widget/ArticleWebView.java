package itkach.aard2.widget;

import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Handler;
import android.util.AttributeSet;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.webkit.WebResourceErrorCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.color.MaterialColors;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.Timer;
import java.util.TimerTask;
import java.util.TreeSet;

import itkach.aard2.R;
import itkach.aard2.SlobHelper;
import itkach.aard2.article.ArticleCollectionActivity;
import itkach.aard2.audio.DictAudioPlayer;
import itkach.aard2.descriptor.BlobDescriptor;
import itkach.aard2.prefs.ArticleViewPrefs;
import itkach.aard2.prefs.UserStylesPrefs;
import itkach.aard2.utils.StyleJsUtils;
import itkach.aard2.utils.Utils;

public class ArticleWebView extends SearchableWebView {
    public static final String TAG = ArticleWebView.class.getSimpleName();

    /**
     * Applies a quiet editorial reading surface to dictionary content. It deliberately
     * leaves the source DOM intact: every heading and definition remains visible, and
     * dictionaries keep their own semantic structure and navigation anchors.
     */
    private static final String WORDWISE_ARTICLE_STYLE_SCRIPT = """
            (function () {
              var root = document.documentElement;
              var themeClass = '__WW_THEME__';
              root.classList.remove('ww-light', 'ww-dark');
              root.classList.add(themeClass);
              var oldStyle = document.getElementById('wordwise-article-style');
              if (oldStyle) oldStyle.remove();

              var style = document.createElement('style');
              style.id = 'wordwise-article-style';
              style.textContent = `
                .ww-light {
                  color-scheme: light;
                  --ww-paper:#F5F6F8; --ww-ink:#1B1B1F; --ww-muted:#5F6368;
                  --ww-accent:#405B91; --ww-link:#315DA8; --ww-line:#C4C7CF;
                  --ww-soft:#E7EAF2; --ww-soft-alt:#EFF1F7; --ww-code:#E2E5EC;
                }
                .ww-dark {
                  color-scheme: dark;
                  --ww-paper:#171A20; --ww-ink:#E3E7ED; --ww-muted:#BEC7D2;
                  --ww-accent:#B7C9DF; --ww-link:#B7C9DF; --ww-line:#48515E;
                  --ww-soft:#2B323C; --ww-soft-alt:#242A32; --ww-code:#333B46;
                }
                html.ww-light, html.ww-light body,
                html.ww-dark, html.ww-dark body {
                  background:var(--ww-paper)!important;
                  background-color:var(--ww-paper)!important;
                  color:var(--ww-ink)!important;
                }
                html.ww-light body *, html.ww-dark body * {
                  color:var(--ww-ink)!important;
                  background-color:transparent!important;
                  box-shadow:none!important;
                  text-shadow:none!important;
                  border-color:var(--ww-line)!important;
                  font-family:system-ui,-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif!important;
                }
                html, body {
                  max-width:100%!important;
                  overflow-x:hidden!important;
                }
                body {
                  box-sizing:border-box!important;
                  margin:16px 16px 28px!important;
                  padding:0!important;
                  font-size:1rem!important;
                  line-height:1.62!important;
                  -webkit-text-size-adjust:100%;
                  overflow-wrap:break-word;
                  word-break:normal;
                }
                html.ww-light body h1, html.ww-dark body h1 {
                  color:var(--ww-ink)!important;
                  font-size:1.72rem!important;
                  font-weight:750!important;
                  letter-spacing:-.025em!important;
                  line-height:1.18!important;
                  margin:.2em 0 .8em!important;
                  padding:.72em .82em!important;
                  border:1px solid var(--ww-line)!important;
                  border-radius:18px!important;
                  background:var(--ww-soft)!important;
                }
                html.ww-light body h2, html.ww-dark body h2 {
                  color:var(--ww-accent)!important;
                  font-size:1.18rem!important;
                  font-weight:650!important;
                  letter-spacing:-.012em!important;
                  line-height:1.32!important;
                  margin:1.55em 0 .62em!important;
                  padding:.62em .78em!important;
                  border:1px solid var(--ww-line)!important;
                  border-radius:14px!important;
                  background:var(--ww-soft)!important;
                }
                html.ww-light body h3, html.ww-dark body h3 {
                  color:var(--ww-accent)!important;
                  font-size:1.08rem!important;
                  font-weight:700!important;
                  line-height:1.38!important;
                  margin:1.2em 0 .42em!important;
                  padding:0!important;
                  background:transparent!important;
                }
                html.ww-light body h4, html.ww-light body h5, html.ww-light body h6,
                html.ww-dark body h4, html.ww-dark body h5, html.ww-dark body h6 {
                  color:var(--ww-accent)!important;
                  font-size:1rem!important;
                  font-weight:680!important;
                  line-height:1.4!important;
                  margin:1em 0 .35em!important;
                  background:transparent!important;
                }
                html.ww-light body a, html.ww-dark body a,
                html.ww-light body a:visited, html.ww-dark body a:visited {
                  color:var(--ww-link)!important;
                  text-decoration-thickness:1px;
                  text-underline-offset:.16em;
                }
                /* Preserve the dictionary's native audio icon and clickable anchor. */
                html.ww-light body a[href*="playAudio"],
                html.ww-light body a[onclick*="playAudio"],
                html.ww-dark body a[href*="playAudio"],
                html.ww-dark body a[onclick*="playAudio"] {
                  display:inline-flex!important;
                  align-items:center!important;
                  width:auto!important;
                  min-width:0!important;
                  max-width:100%!important;
                  height:auto!important;
                  margin:0 .12em!important;
                  padding:0!important;
                  overflow:visible!important;
                  vertical-align:middle!important;
                  white-space:nowrap!important;
                  text-decoration:none!important;
                }
                html.ww-light body a[href*="playAudio"] img,
                html.ww-light body a[onclick*="playAudio"] img,
                html.ww-dark body a[href*="playAudio"] img,
                html.ww-dark body a[onclick*="playAudio"] img {
                  display:inline-block!important;
                  max-width:none!important;
                  vertical-align:middle!important;
                }
                html.ww-light body a[href*="playAudio"],
                html.ww-light body a[onclick*="playAudio"],
                html.ww-dark body a[href*="playAudio"],
                html.ww-dark body a[onclick*="playAudio"],
                html.ww-light body a[href$=".mp3" i],
                html.ww-dark body a[href$=".mp3" i],
                html.ww-light body a[href$=".wav" i],
                html.ww-dark body a[href$=".wav" i],
                html.ww-light body a[href$=".ogg" i],
                html.ww-dark body a[href$=".ogg" i],
                html.ww-light body a[href$=".spx" i],
                html.ww-dark body a[href$=".spx" i],
                html.ww-light body .audio, html.ww-dark body .audio,
                html.ww-light body .audio-link, html.ww-dark body .audio-link,
                html.ww-light body .audio-button, html.ww-dark body .audio-button,
                html.ww-light body .sound, html.ww-dark body .sound,
                html.ww-light body .sound-link, html.ww-dark body .sound-link,
                html.ww-light body .dsl-sound, html.ww-dark body .dsl-sound {
                  display:inline!important;
                  width:auto!important;
                  min-width:0!important;
                  max-width:none!important;
                  white-space:nowrap!important;
                  word-break:keep-all!important;
                  overflow-wrap:normal!important;
                  word-wrap:normal!important;
                  vertical-align:baseline!important;
                  padding:0!important;
                  border:0!important;
                  border-radius:0!important;
                  background:transparent!important;
                }
                /* Keep native Wiktionary/MediaWiki audio buttons visible and tappable. */
                html.ww-light body .audio, html.ww-dark body .audio,
                html.ww-light body .audio-link, html.ww-dark body .audio-link,
                html.ww-light body .audio-button, html.ww-dark body .audio-button,
                html.ww-light body .sound, html.ww-dark body .sound,
                html.ww-light body .sound-link, html.ww-dark body .sound-link,
                html.ww-light body .dsl-sound, html.ww-dark body .dsl-sound,
                html.ww-light body .mw-tmh-player, html.ww-dark body .mw-tmh-player,
                html.ww-light body a[href*="playAudio"], html.ww-dark body a[href*="playAudio"],
                html.ww-light body a[onclick*="playAudio"], html.ww-dark body a[onclick*="playAudio"],
                html.ww-light body a[href*=".ogg"], html.ww-dark body a[href*=".ogg"],
                html.ww-light body a[href*=".mp3"], html.ww-dark body a[href*=".mp3"],
                html.ww-light body a[href*=".wav"], html.ww-dark body a[href*=".wav"],
                html.ww-light body a[href*=".spx"], html.ww-dark body a[href*=".spx"] {
                  visibility:visible!important;
                  opacity:1!important;
                  filter:none!important;
                  pointer-events:auto!important;
                  -webkit-text-fill-color:currentColor!important;
                }
                html.ww-light body .audio *, html.ww-dark body .audio *,
                html.ww-light body .mw-tmh-player *, html.ww-dark body .mw-tmh-player * {
                  visibility:visible!important;
                  opacity:1!important;
                  pointer-events:auto!important;
                }
                /* Keep the native media control from shrinking to a 1–2px sliver
                   inside Wiktionary's pronunciation table cells. */
                html.ww-light body td:has(audio), html.ww-dark body td:has(audio),
                html.ww-light body th:has(audio), html.ww-dark body th:has(audio) {
                  min-width:190px!important;
                  white-space:nowrap!important;
                  vertical-align:middle!important;
                }
                html.ww-light body audio, html.ww-dark body audio {
                  display:inline-block!important;
                  box-sizing:border-box!important;
                  width:190px!important;
                  min-width:180px!important;
                  max-width:190px!important;
                  height:40px!important;
                  flex:0 0 190px!important;
                  padding:0!important;
                  border:1px solid var(--ww-line)!important;
                  border-radius:9px!important;
                  background:var(--ww-soft)!important;
                  color-scheme:inherit!important;
                  vertical-align:middle!important;
                }
                /* Reserve room for Wiktionary's adjacent source-file link so it
                   stays fully on-screen beside the native audio player. */
                html.ww-light body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href*="Special:Redirect/file"]),
                html.ww-dark body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href*="Special:Redirect/file"]) {
                  table-layout:fixed!important;
                }
                html.ww-light body td:has(audio), html.ww-dark body td:has(audio) {
                  width:58%!important;
                  min-width:0!important;
                  overflow:hidden!important;
                }
                html.ww-light body td:has(a[href*="Special:Redirect/file"]),
                html.ww-dark body td:has(a[href*="Special:Redirect/file"]) {
                  width:18%!important;
                  min-width:0!important;
                  white-space:nowrap!important;
                  overflow:visible!important;
                }
                html.ww-light body td:has(audio) audio,
                html.ww-dark body td:has(audio) audio {
                  width:100%!important;
                  min-width:0!important;
                  max-width:100%!important;
                  flex:1 1 auto!important;
                }
                html.ww-light body td:has(a[href*="Special:Redirect/file"]) a[href*="Special:Redirect/file"],
                html.ww-dark body td:has(a[href*="Special:Redirect/file"]) a[href*="Special:Redirect/file"] {
                  display:inline-flex!important;
                  box-sizing:border-box!important;
                  max-width:100%!important;
                  min-width:0!important;
                  white-space:nowrap!important;
                }
                /* Wiktionary audio controls are playAudio links inside pronunciation tables. */
                html.ww-light body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]),
                html.ww-dark body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) {
                  display:table!important;
                  width:100%!important;
                  max-width:100%!important;
                  table-layout:auto!important;
                  border:0!important;
                  border-collapse:separate!important;
                  background:transparent!important;
                }
                html.ww-light body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) tr,
                html.ww-dark body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) tr,
                html.ww-light body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) td,
                html.ww-dark body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) td,
                html.ww-light body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) th,
                html.ww-dark body table:has(audio, a[href*="playAudio"], a[onclick*="playAudio"], a[href$=".mp3" i], a[href$=".ogg" i], a[href$=".wav" i], a[href$=".spx" i]) th {
                  border:0!important;
                  background:transparent!important;
                  padding:0 .18em!important;
                  vertical-align:middle!important;
                }
                html.ww-light body .audio *, html.ww-dark body .audio *,
                html.ww-light body .audio-link *, html.ww-dark body .audio-link *,
                html.ww-light body .audio-button *, html.ww-dark body .audio-button *,
                html.ww-light body .sound *, html.ww-dark body .sound *,
                html.ww-light body .sound-link *, html.ww-dark body .sound-link *,
                html.ww-light body .dsl-sound *, html.ww-dark body .dsl-sound *,
                html.ww-light body a[href*="playAudio"] *,
                html.ww-light body a[onclick*="playAudio"] *,
                html.ww-dark body a[href*="playAudio"] *,
                html.ww-dark body a[onclick*="playAudio"] *,
                html.ww-light body a[href$=".mp3" i] *,
                html.ww-dark body a[href$=".mp3" i] *,
                html.ww-light body a[href$=".wav" i] *,
                html.ww-dark body a[href$=".wav" i] *,
                html.ww-light body a[href$=".ogg" i] *,
                html.ww-dark body a[href$=".ogg" i] *,
                html.ww-light body a[href$=".spx" i] *,
                html.ww-dark body a[href$=".spx" i] * {
                  white-space:nowrap!important;
                  word-break:keep-all!important;
                  overflow-wrap:normal!important;
                  word-wrap:normal!important;
                }
                /* Give dictionary audio links a real touch target while keeping their
                   original href/onclick playback handlers intact. */
                html.ww-light body a[href*="playAudio"],
                html.ww-light body a[onclick*="playAudio"],
                html.ww-dark body a[href*="playAudio"],
                html.ww-dark body a[onclick*="playAudio"],
                html.ww-light body a[href$=".mp3" i],
                html.ww-dark body a[href$=".mp3" i],
                html.ww-light body a[href$=".ogg" i],
                html.ww-dark body a[href$=".ogg" i],
                html.ww-light body a[href$=".wav" i],
                html.ww-dark body a[href$=".wav" i],
                html.ww-light body a[href$=".spx" i],
                html.ww-dark body a[href$=".spx" i] {
                  display:inline-flex!important;
                  align-items:center!important;
                  justify-content:center!important;
                  box-sizing:border-box!important;
                  min-width:44px!important;
                  min-height:44px!important;
                  padding:8px!important;
                  margin:2px 4px!important;
                  border:1px solid var(--ww-line)!important;
                  border-radius:10px!important;
                  background:var(--ww-soft)!important;
                  vertical-align:middle!important;
                  text-decoration:none!important;
                  cursor:pointer!important;
                  touch-action:manipulation!important;
                }
                html.ww-light body a[href*="playAudio"] img,
                html.ww-light body a[onclick*="playAudio"] img,
                html.ww-dark body a[href*="playAudio"] img,
                html.ww-dark body a[onclick*="playAudio"] img,
                html.ww-light body a[href$=".mp3" i] img,
                html.ww-dark body a[href$=".mp3" i] img,
                html.ww-light body a[href$=".ogg" i] img,
                html.ww-dark body a[href$=".ogg" i] img,
                html.ww-light body a[href$=".wav" i] img,
                html.ww-dark body a[href$=".wav" i] img,
                html.ww-light body a[href$=".spx" i] img,
                html.ww-dark body a[href$=".spx" i] img {
                  display:block!important;
                  width:20px!important;
                  height:20px!important;
                  max-width:none!important;
                  object-fit:contain!important;
                }
                html.ww-light body .mw-tmh-player,
                html.ww-dark body .mw-tmh-player {
                  display:inline-flex!important;
                  align-items:center!important;
                  min-height:44px!important;
                  max-width:100%!important;
                  vertical-align:middle!important;
                }
                html.ww-light body .mw-tmh-player button,
                html.ww-dark body .mw-tmh-player button,
                html.ww-light body .mw-tmh-player [role="button"],
                html.ww-dark body .mw-tmh-player [role="button"] {
                  min-width:44px!important;
                  min-height:44px!important;
                  box-sizing:border-box!important;
                  padding:8px!important;
                  cursor:pointer!important;
                  touch-action:manipulation!important;
                }
                html.ww-light body details.ww-section,
                html.ww-dark body details.ww-section {
                  margin:1.05em 0!important;
                  padding:0!important;
                  border:0!important;
                  background:transparent!important;
                }
                html.ww-light body details.ww-section > summary,
                html.ww-dark body details.ww-section > summary {
                  display:flex!important;
                  align-items:center!important;
                  gap:.55em!important;
                  list-style:none!important;
                  cursor:pointer!important;
                  color:var(--ww-accent)!important;
                  font-size:1em!important;
                  font-weight:700!important;
                  line-height:1.35!important;
                  padding:.12em 0!important;
                  margin:0 0 .45em!important;
                  border:0!important;
                  background:transparent!important;
                }
                html.ww-light body details.ww-section > summary::-webkit-details-marker,
                html.ww-dark body details.ww-section > summary::-webkit-details-marker { display:none!important; }
                html.ww-light body details.ww-section > summary::before,
                html.ww-dark body details.ww-section > summary::before {
                  content:"▶";
                  display:inline-block;
                  color:var(--ww-accent)!important;
                  font-size:.78em!important;
                  transition:transform .16s ease;
                }
                html.ww-light body details.ww-section[open] > summary::before,
                html.ww-dark body details.ww-section[open] > summary::before {
                  transform:rotate(90deg);
                }
                html.ww-light body .pos, html.ww-light body .part-of-speech,
                html.ww-light body .partOfSpeech, html.ww-light body dt,
                html.ww-dark body .pos, html.ww-dark body .part-of-speech,
                html.ww-dark body .partOfSpeech, html.ww-dark body dt {
                  color:var(--ww-accent)!important;
                  font-weight:700!important;
                }
                html.ww-light body .pron, html.ww-light body .pronunciation,
                html.ww-light body .example, html.ww-light body .examples, html.ww-light body .ex,
                html.ww-dark body .pron, html.ww-dark body .pronunciation,
                html.ww-dark body .example, html.ww-dark body .examples, html.ww-dark body .ex {
                  color:var(--ww-muted)!important;
                }
                p,li,dd,td,th { line-height:1.62!important; }
                p { margin:.58em 0!important; }
                b,strong { font-weight:700!important; }
                dl { margin:.8em 0!important; }
                dd { margin:.25em 0 .7em 1.15em!important; }
                hr { border:0!important; border-top:1px solid var(--ww-line)!important; margin:1.25em 0!important; }
                blockquote {
                  margin:1em 0!important;
                  padding:.72em .95em!important;
                  border:0!important;
                  border-left:3px solid var(--ww-accent)!important;
                  border-radius:0 10px 10px 0!important;
                  background:var(--ww-soft-alt)!important;
                  color:var(--ww-muted)!important;
                }
                pre,code,tt {
                  border-radius:6px!important;
                  background:var(--ww-code)!important;
                  color:var(--ww-ink)!important;
                }
                pre { padding:.8em!important; overflow-x:auto!important; }
                code { padding:.08em .24em!important; }
                mark { background:var(--ww-soft)!important; color:var(--ww-ink)!important; }
                table { border-collapse:collapse!important; width:auto!important; max-width:100%!important; border-color:var(--ww-line)!important; }
                td,th { max-width:100%!important; overflow-wrap:break-word!important; }
                th { background:var(--ww-soft)!important; color:var(--ww-accent)!important; font-weight:700!important; }
                th,td { border:1px solid var(--ww-line)!important; padding:.44em .56em!important; }
                img,video,svg,canvas { max-width:100%!important; height:auto; }
                ul,ol { padding-inline-start:1.4em!important; }
                li { margin-block:.22em!important; }
                ::selection { background:var(--ww-accent); color:var(--ww-paper); }
                /* Keep the complete Wiktionary source label, including its closing
                   parenthesis, on one line in the narrow file-link table cell. */
                html.ww-light body td:has(a[href*="Special:Redirect/file"]),
                html.ww-dark body td:has(a[href*="Special:Redirect/file"]) {
                  width:1%!important;
                  min-width:4.8em!important;
                  white-space:nowrap!important;
                  word-break:keep-all!important;
                  overflow-wrap:normal!important;
                  word-wrap:normal!important;
                }
                html.ww-light body td:has(a[href*="Special:Redirect/file"]) *,
                html.ww-dark body td:has(a[href*="Special:Redirect/file"]) * {
                  white-space:nowrap!important;
                  word-break:keep-all!important;
                  overflow-wrap:normal!important;
                  word-wrap:normal!important;
                }
                html.ww-light body td:has(a[href*="Special:Redirect/file"]) a[href*="Special:Redirect/file"],
                html.ww-dark body td:has(a[href*="Special:Redirect/file"]) a[href*="Special:Redirect/file"] {
                  display:inline-block!important;
                  width:max-content!important;
                  max-width:none!important;
                  min-width:max-content!important;
                  flex:none!important;
                }
              
                /* Compact pronunciation layout: the audio control must fit even when
                   Wiktionary appends a long dialect/phonetic label. */
                html.ww-light body details.ww-section:has(> summary:first-child),
                html.ww-dark body details.ww-section:has(> summary:first-child) {
                  max-width:100%!important;
                }
                html.ww-light body details.ww-section > .ww-section-content,
                html.ww-dark body details.ww-section > .ww-section-content {
                  font-size:.86em!important;
                  line-height:1.32!important;
                  max-width:100%!important;
                  overflow:visible!important;
                }
                html.ww-light body details.ww-section > .ww-section-content table,
                html.ww-dark body details.ww-section > .ww-section-content table {
                  width:100%!important;
                  max-width:100%!important;
                  table-layout:auto!important;
                  border-collapse:collapse!important;
                }
                html.ww-light body details.ww-section > .ww-section-content td,
                html.ww-dark body details.ww-section > .ww-section-content td,
                html.ww-light body details.ww-section > .ww-section-content th,
                html.ww-dark body details.ww-section > .ww-section-content th {
                  padding:0 .12em!important;
                  min-width:0!important;
                  max-width:100%!important;
                  white-space:normal!important;
                  overflow-wrap:anywhere!important;
                  vertical-align:middle!important;
                }
                html.ww-light body details.ww-section > .ww-section-content audio,
                html.ww-dark body details.ww-section > .ww-section-content audio {
                  width:150px!important;
                  min-width:0!important;
                  max-width:100%!important;
                  height:32px!important;
                }
                html.ww-light body details.ww-section > .ww-section-content a[href*="playAudio"],
                html.ww-dark body details.ww-section > .ww-section-content a[href*="playAudio"],
                html.ww-light body details.ww-section > .ww-section-content a[onclick*="playAudio"],
                html.ww-dark body details.ww-section > .ww-section-content a[onclick*="playAudio"] {
                  min-width:34px!important;
                  min-height:34px!important;
                  width:auto!important;
                  height:auto!important;
                  padding:4px!important;
                  margin:1px 2px!important;
                  flex:0 0 auto!important;
                }
                html.ww-light body details.ww-section > .ww-section-content a[href*="Special:Redirect/file"],
                html.ww-dark body details.ww-section > .ww-section-content a[href*="Special:Redirect/file"] {
                  display:none!important;
                }
`;
              (document.head || root).appendChild(style);

              function normalizeAudioControls() {
                var audioSelector = 'audio,a[onclick*="playAudio"],a[href*="playAudio"],a[href$=".mp3" i],a[href$=".wav" i],a[href$=".ogg" i],a[href$=".spx" i],.audio,.audio-link,.audio-button,.sound,.sound-link,.dsl-sound,button[aria-label*="audio" i],button[title*="audio" i]';
                document.querySelectorAll(audioSelector).forEach(function (el) {
                  var isNativeAudio = el.tagName === 'AUDIO';
                  el.style.setProperty('display', isNativeAudio ? 'block' : 'inline-flex', 'important');
                  el.style.setProperty('width', isNativeAudio ? 'min(100%, 190px)' : 'auto', 'important');
                  el.style.setProperty('min-width', '0', 'important');
                  el.style.setProperty('max-width', '100%', 'important');
                  var audioLabel = el.closest('span.audio,span.audio-link,span.audio-button,span.sound,span.sound-link,span.dsl-sound');
                  if (!audioLabel && el.parentElement && el.parentElement.tagName === 'SPAN'
                      && (el.parentElement.textContent || '').length <= 80) {
                    audioLabel = el.parentElement;
                  }
                  if (audioLabel) {
                    audioLabel.style.setProperty('display', 'inline-block', 'important');
                    audioLabel.style.setProperty('white-space', 'normal', 'important');
                    audioLabel.style.setProperty('word-break', 'keep-all', 'important');
                    audioLabel.style.setProperty('overflow-wrap', 'normal', 'important');
                    audioLabel.style.setProperty('width', 'auto', 'important');
                    audioLabel.style.setProperty('max-width', '100%', 'important');
                    audioLabel.style.setProperty('overflow', 'visible', 'important');
                    audioLabel.style.setProperty('vertical-align', 'middle', 'important');
                    audioLabel.style.setProperty('box-sizing', 'border-box', 'important');
                  }
                  var audioTable = el.closest('table');
                  if (audioTable && (el.tagName === 'AUDIO' || audioTable.querySelector('audio,a[href*="playAudio"], a[onclick*="playAudio"],a[href$=".mp3" i],a[href$=".ogg" i],a[href$=".wav" i],a[href$=".spx" i]'))) {
                    audioTable.style.setProperty('display', 'table', 'important');
                    audioTable.style.setProperty('width', '100%', 'important');
                    audioTable.style.setProperty('max-width', '100%', 'important');
                    audioTable.style.setProperty('table-layout', 'auto', 'important');
                    audioTable.style.setProperty('border', '0', 'important');
                    audioTable.style.setProperty('border-collapse', 'separate', 'important');
                    audioTable.style.setProperty('background', 'transparent', 'important');
                    audioTable.querySelectorAll('tr,td,th').forEach(function (cell) {
                      cell.style.setProperty('border', '0', 'important');
                      cell.style.setProperty('background', 'transparent', 'important');
                      cell.style.setProperty('padding', '0 .18em', 'important');
                      cell.style.setProperty('vertical-align', 'middle', 'important');
                      cell.style.setProperty('max-width', '100%', 'important');
                      cell.style.setProperty('overflow', 'visible', 'important');
                      cell.style.setProperty('white-space', 'normal', 'important');
                    });
                  }
                  if (isNativeAudio) {
                    el.style.setProperty('width', 'min(100%, 190px)', 'important');
                    el.style.setProperty('min-width', '0', 'important');
                    el.style.setProperty('max-width', '100%', 'important');
                    el.style.setProperty('height', '36px', 'important');
                    el.style.setProperty('padding', '0', 'important');
                    el.style.setProperty('border', '0', 'important');
                    el.style.setProperty('background', 'transparent', 'important');
                  }
                  el.style.setProperty('white-space', 'nowrap', 'important');
                  el.style.setProperty('word-break', 'keep-all', 'important');
                  el.style.setProperty('overflow-wrap', 'normal', 'important');
                  el.style.setProperty('word-wrap', 'normal', 'important');
                  el.querySelectorAll('*').forEach(function (child) {
                    child.style.setProperty('white-space', 'nowrap', 'important');
                    child.style.setProperty('word-break', 'keep-all', 'important');
                    child.style.setProperty('overflow-wrap', 'normal', 'important');
                  });
                });
              }

              function collapseNamedSections() {
                var names = /^(?:etymology(?: +[0-9]+)?|pronunciation(?: +[0-9]+)?)$/i;
                var candidates = Array.from(document.body.querySelectorAll('h1,h2,h3,h4,h5,h6,p,div,dt,strong,b'));
                candidates.forEach(function (heading) {
                  if (!heading.parentNode || heading.closest('details.ww-section')) return;
                  var label = (heading.textContent || '').replace(/[：:▼▶►▾▸]+$/g, '').trim();
                  if (!names.test(label)) return;
                  if (heading.children.length && Array.from(heading.children).some(function (child) {
                    return !/^(SPAN|B|STRONG|I|EM)$/.test(child.tagName);
                  })) return;
                  var parent = heading.parentNode;
                  var details = document.createElement('details');
                  details.className = 'ww-section';
                  var summary = document.createElement('summary');
                  summary.textContent = label;
                  var headingStyle = window.getComputedStyle(heading);
                  summary.style.setProperty('font-size', headingStyle.fontSize, 'important');
                  summary.style.setProperty('font-weight', headingStyle.fontWeight, 'important');
                  summary.style.setProperty('line-height', headingStyle.lineHeight, 'important');
                  summary.style.setProperty('letter-spacing', headingStyle.letterSpacing, 'important');
                  var content = document.createElement('div');
                  content.className = 'ww-section-content';
                  parent.insertBefore(details, heading);
                  details.appendChild(summary);
                  details.appendChild(content);
                  var node = heading.nextSibling;
                  heading.remove();
                  while (node) {
                    var next = node.nextSibling;
                    var isNextHeading = node.nodeType === 1 && (/^H[1-6]$/.test(node.tagName)
                      || (node.matches('p,div,dt') && names.test((node.textContent || '').trim())));
                    if (isNextHeading) break;
                    content.appendChild(node);
                    node = next;
                  }
                });
              }

              // Keep dictionary-provided audio controls untouched. Their native markup,
              // icon styling and click handlers must remain intact in the WebView.
              collapseNamedSections();

              // Remove Wiktionary's redundant "(file)" source label from the DOM,
              // including its table cell. CSS-only hiding left a blank cell in some
              // dictionary markup variants and caused the player to be clipped.
              function removePronunciationFileLabels() {
                var pronunciationSections = Array.from(document.querySelectorAll('details.ww-section'))
                  .filter(function (section) {
                    return /^pronunciation(?:\\s+\\d+)?$/i.test(
                      (section.querySelector(':scope > summary')?.textContent || '').trim());
                  });
                pronunciationSections.forEach(function (section) {
                  section.querySelectorAll('a').forEach(function (link) {
                    var label = (link.textContent || '').replace(/\\s+/g, '').toLowerCase();
                    var href = link.getAttribute('href') || '';
                    if (label === '(file)' || /Special:Redirect\\/file/i.test(href)) {
                      var cell = link.closest('td,th');
                      if (cell && cell.querySelectorAll('a').length === 1
                          && (cell.textContent || '').replace(/\\s+/g, '') === link.textContent.replace(/\\s+/g, '')) {
                        cell.remove();
                      } else {
                        link.remove();
                      }
                    }
                  });
                  section.querySelectorAll('table').forEach(function (table) {
                    if (table.querySelector('audio,a[href*="playAudio"],a[onclick*="playAudio"]')) {
                      table.style.setProperty('width', '100%', 'important');
                      table.style.setProperty('max-width', '100%', 'important');
                      table.style.setProperty('table-layout', 'auto', 'important');
                      table.querySelectorAll('td,th').forEach(function (cell) {
                        cell.style.setProperty('min-width', '0', 'important');
                        cell.style.setProperty('max-width', '100%', 'important');
                        cell.style.setProperty('padding', '0 .12em', 'important');
                        cell.style.setProperty('white-space', 'normal', 'important');
                        cell.style.setProperty('overflow-wrap', 'anywhere', 'important');
                      });
                    }
                  });
                });
              }
              removePronunciationFileLabels();

              function clearDictionaryPaint(element) {
                if (!element || element.nodeType !== 1 || !element.style) return;
                // MediaWiki/Wiktionary audio buttons can be rendered with inline
                // backgrounds or styled descendants. Do not strip their paint:
                // doing so leaves the reserved button area blank and unusable.
                if (element.closest('audio,.audio,.audio-link,.audio-button,.sound,.sound-link,.dsl-sound,.mw-tmh-player,a[href*="playAudio"],a[onclick*="playAudio"],a[href*=".ogg"],a[href*=".mp3"],a[href*=".wav"],a[href*=".spx"],a[href*="Special:Redirect/file"]')) return;
                var tag = element.tagName.toLowerCase();
                if (!['img','svg','video','canvas'].includes(tag)) {
                  element.style.removeProperty('background');
                  element.style.removeProperty('background-color');
                  element.style.removeProperty('background-image');
                  element.style.removeProperty('box-shadow');
                }
                element.style.removeProperty('color');
                element.style.removeProperty('border-color');
              }
              if (document.body) {
                document.querySelectorAll('body *').forEach(clearDictionaryPaint);
                var observer = new MutationObserver(function (records) {
                  records.forEach(function (record) {
                    record.addedNodes.forEach(function (node) {
                      if (node.nodeType === 1) {
                        clearDictionaryPaint(node);
                        node.querySelectorAll && node.querySelectorAll('*').forEach(clearDictionaryPaint);
                      }
                    });
                  });
                });
                observer.observe(document.body, {childList:true, subtree:true});
              }
              root.style.setProperty('background-color','var(--ww-paper)','important');
              if (document.body) document.body.style.setProperty('background-color','var(--ww-paper)','important');
            })();
            """;

    public static final String LOCALHOST = SlobHelper.LOCALHOST;

    private static final Set<String> EXTERNAL_SCHEMES = new HashSet<String>() {{
        add("https");
        add("ftp");
        add("sftp");
        add("mailto");
        add("geo");
    }};

    private final String defaultStyleTitle;
    private final String autoStyleTitle;

    private boolean isExternal(Uri uri) {
        String scheme = uri.getScheme();
        String host = uri.getHost();

        return EXTERNAL_SCHEMES.contains(scheme) || ("http".equals(scheme) && !LOCALHOST.equals(host));
    }

    private SortedSet<String> styleTitles = new TreeSet<>();

    private String currentSlobId;
    private String currentSlobUri;

    private final ConnectivityManager connectivityManager;
    private final Timer timer;
    private final TimerTask applyStylePref;
    private final DictAudioPlayer audioPlayer = new DictAudioPlayer();
    private boolean destroyed;

    private boolean forceLoadRemoteContent;

    @Nullable
    private Runnable onHistoryChangedListener;

    @JavascriptInterface
    public void setStyleTitles(String[] titles) {
        Log.d(TAG, String.format("Got %d style titles", titles.length));
        if (titles.length == 0) {
            return;
        }
        SortedSet<String> newStyleTitlesSet = new TreeSet<>(Arrays.asList(titles));
        if (!styleTitles.equals(newStyleTitlesSet)) {
            styleTitles = newStyleTitlesSet;
            ArticleViewPrefs.setAvailableStyles(currentSlobUri, styleTitles);
        }

        if (Log.isLoggable(TAG, Log.DEBUG)) {
            for (String title : titles) {
                Log.d(TAG, title);
            }
        }
    }

    public ArticleWebView(Context context) {
        this(context, null);
    }

    public ArticleWebView(Context context, AttributeSet attrs) {
        super(context, attrs);

        connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        setBackgroundColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, Color.WHITE));

        WebSettings settings = getSettings();
        settings.setJavaScriptEnabled(!ArticleViewPrefs.disableJavaScript());
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);


        // always load from cache if possible to prevent remote access as much as possible
        if (ArticleViewPrefs.loadRemoteContentOnlyIfNotCached()) {
            settings.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK) && ArticleViewPrefs.enableForceDark()) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true);
        }

        Resources r = getResources();
        defaultStyleTitle = r.getString(R.string.default_style_title);
        autoStyleTitle = r.getString(R.string.auto_style_title);

        addJavascriptInterface(this, "$SLOB");

        timer = new Timer();

        final Runnable applyStyleRunnable = this::applyStylePref;

        applyStylePref = new TimerTask() {
            @Override
            public void run() {
                Handler handler = getHandler();
                if (handler != null) {
                    handler.post(applyStyleRunnable);
                }
            }
        };

        setWebViewClient(new WebViewClient());

        setOnLongClickListener(view -> {
            HitTestResult hitTestResult = getHitTestResult();
            int resultType = hitTestResult.getType();
            Log.d(TAG, String.format(
                    "Long tap on element %s (%s)",
                    resultType,
                    hitTestResult.getExtra()));
            if (resultType == HitTestResult.SRC_ANCHOR_TYPE ||
                    resultType == HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                String url = hitTestResult.getExtra();
                Uri uri = Uri.parse(url);
                if (isExternal(uri)) {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.addFlags(Intent.FLAG_ACTIVITY_CLEAR_WHEN_TASK_RESET);
                    share.putExtra(Intent.EXTRA_TEXT, url);
                    getContext().startActivity(Intent.createChooser(share, "Share Link"));
                    return true;
                }
            }
            return false;
        });

        applyTextZoomPref();
    }

    public void setForceLoadRemoteContent(boolean forceLoadRemoteContent) {
        this.forceLoadRemoteContent = forceLoadRemoteContent;
    }

    public void setOnHistoryChangedListener(@Nullable Runnable onHistoryChangedListener) {
        this.onHistoryChangedListener = onHistoryChangedListener;
    }

    private boolean allowRemoteContent() {
        if (forceLoadRemoteContent) {
            return true;
        }
        String prefValue = ArticleViewPrefs.getRemoteContentPreference();
        switch (prefValue) {
            case ArticleViewPrefs.PREF_REMOTE_CONTENT_ALWAYS:
                return true;
            case ArticleViewPrefs.PREF_REMOTE_CONTENT_NEVER:
                return false;
            case ArticleViewPrefs.PREF_REMOTE_CONTENT_WIFI:
                NetworkInfo networkInfo = connectivityManager.getActiveNetworkInfo();
                if (networkInfo != null) {
                    int networkType = networkInfo.getType();
                    return networkType == ConnectivityManager.TYPE_WIFI || networkType == ConnectivityManager.TYPE_ETHERNET;
                }
                break;
        }
        return false;
    }

    public String[] getAvailableStyles() {
        List<String> names = UserStylesPrefs.listStyleNames();
        Collections.sort(names);
        names.addAll(styleTitles);
        names.add(defaultStyleTitle);
        names.add(autoStyleTitle);
        return names.toArray(new String[0]);
    }

    private String getAutoStyle() {
        if (Utils.isNightMode(getContext())) {
            for (String title : styleTitles) {
                String titleLower = title.toLowerCase(Locale.ROOT);
                if (titleLower.contains("night") || titleLower.contains("dark")) {
                    return title;
                }
            }
        }
        Log.d(TAG, "Auto style will return " + defaultStyleTitle);
        return defaultStyleTitle;
    }

    private void setStyle(String styleTitle) {
        String js;
        if (UserStylesPrefs.hasStyle(styleTitle)) {
            String css = UserStylesPrefs.getStylesheet(styleTitle);
            String elementId = getCurrentSlobId();
            js = String.format("javascript:" + StyleJsUtils.getUserStyleJs(), elementId, css);
        } else {
            js = String.format(
                    "javascript:" + StyleJsUtils.getClearUserStyleJs() + StyleJsUtils.getSetCannedStyleJs(),
                    getCurrentSlobId(), styleTitle);
        }
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, js);
        }
        if (getSettings().getJavaScriptEnabled()) {
            String script = js.startsWith("javascript:") ? js.substring("javascript:".length()) : js;
            // Apply WordWise reading styles after the dictionary stylesheet has completed.
            evaluateJavascript(script, value -> post(this::applyWordWiseArticleTheme));
        } else {
            loadUrl(js);
        }
    }

    private void applyWordWiseArticleTheme() {
        if (!getSettings().getJavaScriptEnabled()) return;
        String theme = Utils.isNightMode(getContext()) ? "ww-dark" : "ww-light";
        evaluateJavascript(WORDWISE_ARTICLE_STYLE_SCRIPT.replace("__WW_THEME__", theme), null);
    }

    public void applyTextZoomPref() {
        int textZoom = ArticleViewPrefs.getPreferredZoomLevel();
        WebSettings settings = getSettings();
        settings.setTextZoom(textZoom);
    }

    private void saveTextZoomPref() {
        int textZoom = getSettings().getTextZoom();
        ArticleViewPrefs.setPreferredZoomLevel(textZoom);
    }

    private String getCurrentSlobId() {
        return currentSlobId;
    }

    private void loadAvailableStylesPref() {
        if (currentSlobUri == null) {
            Log.w(TAG, "Can't load article view available styles pref - slob uri is null");
            return;
        }
        Log.d(TAG, "Available styles before pref load: " + styleTitles.size());
        styleTitles = ArticleViewPrefs.getAvailableStyles(currentSlobUri);
        Log.d(TAG, "Loaded available styles: " + styleTitles.size());
    }

    public void saveStylePref(String styleTitle) {
        if (currentSlobUri == null) {
            Log.w(TAG, "Can't save article view style pref - slob uri is null");
            return;
        }
        ArticleViewPrefs.setDefaultStyle(currentSlobUri, styleTitle);
    }

    private boolean isAutoStyle(String title) {
        return title.equals(autoStyleTitle);
    }

    @JavascriptInterface
    public String getPreferredStyle() {
        if (currentSlobUri == null) {
            return "";
        }
        String styleTitle = ArticleViewPrefs.getDefaultStyle(currentSlobUri, autoStyleTitle);
        String result = isAutoStyle(styleTitle) ? getAutoStyle() : styleTitle;
        Log.d(TAG, "getPreferredStyle() will return " + result);
        return result;
    }

    @JavascriptInterface
    public String exportStyleSwitcherAs() {
        return "$styleSwitcher";
    }

    @JavascriptInterface
    public void onStyleSet(String title) {
        applyStylePref.cancel();
        post(this::applyWordWiseArticleTheme);
    }

    /**
     * Called from JavaScript (via the {@code $SLOB} interface) to play an audio
     * resource fetched from the SlobServer.  Handles both standard formats
     * (MP3, OGG Vorbis, WAV…) and Ogg-Speex ({@code .spx}).
     *
     * @param url absolute URL of the audio resource (localhost SlobServer URL)
     */
    @JavascriptInterface
    public void playAudio(String url) {
        if (url != null && !url.isEmpty()) {
            audioPlayer.play(url);
        }
    }

    public void applyStylePref() {
        String styleTitle = getPreferredStyle();
        setStyle(styleTitle);
    }

    public boolean textZoomIn() {
        WebSettings settings = getSettings();
        int newZoom = settings.getTextZoom() + 20;
        if (newZoom <= 200) {
            settings.setTextZoom(newZoom);
            saveTextZoomPref();
            return true;
        } else {
            return false;
        }
    }

    public boolean textZoomOut() {
        WebSettings settings = getSettings();
        int newZoom = settings.getTextZoom() - 20;
        if (newZoom >= 40) {
            settings.setTextZoom(newZoom);
            saveTextZoomPref();
            return true;
        } else {
            return false;
        }
    }

    public void resetTextZoom() {
        getSettings().setTextZoom(100);
        saveTextZoomPref();
    }


    @Override
    public void loadUrl(String url, Map<String, String> additionalHttpHeaders) {
        beforeLoadUrl(url);
        super.loadUrl(url, additionalHttpHeaders);
    }

    @Override
    public void loadUrl(String url) {
        beforeLoadUrl(url);
        super.loadUrl(url);
    }

    private void beforeLoadUrl(String url) {
        setCurrentSlobIdFromUrl(url);
        if (!url.startsWith("javascript:")) {
            updateBackgrounColor();
        }
    }

    private void updateBackgrounColor() {
        // Match the app's current Material 3 surface to avoid a white/black flash
        // between the native toolbar and the dictionary's rendered document.
        setBackgroundColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorSurface));
    }

    private void setCurrentSlobIdFromUrl(String url) {
        if (!url.startsWith("javascript:")) {
            Uri uri = Uri.parse(url);
            BlobDescriptor bd = BlobDescriptor.fromUri(uri);
            if (bd != null) {
                currentSlobId = bd.slobId;
                // Try format-agnostic URI first, fall back to slob-specific
                currentSlobUri = SlobHelper.getInstance().getDictionaryUri(currentSlobId);
                if (currentSlobUri == null) {
                    currentSlobUri = SlobHelper.getInstance().getSlobUri(currentSlobId);
                }
                loadAvailableStylesPref();
            } else {
                currentSlobId = null;
                currentSlobUri = null;
            }
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                Log.d(TAG, String.format("currentSlobId set from url %s to %s, uri %s",
                        url, currentSlobId, currentSlobUri));
            }
        }
    }

    @Override
    public void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        // WebView must be detached before destroy(); fragments can otherwise leave it
        // attached during the back-stack transition on some Android WebView versions.
        stopLoading();
        android.view.ViewParent parent = getParent();
        if (parent instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) parent).removeView(this);
        }
        timer.cancel();
        audioPlayer.release();
        super.destroy();
    }

    public class WebViewClient extends WebViewClientCompat {
        private final byte[] EMPTY_BYTE = new byte[0];

        private final Map<String, List<Long>> times = new HashMap<>();

        @Override
        public void onReceivedError(@NonNull WebView view, @NonNull WebResourceRequest request, @NonNull WebResourceErrorCompat error) {
            super.onReceivedError(view, request, error);
            Log.e(TAG, "error while loading article resource: " + request.getUrl() +": " + error.getDescription() );

        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            Log.d(TAG, "onPageStarted: " + url);
            view.setBackgroundColor(MaterialColors.getColor(view, com.google.android.material.R.attr.colorSurface, Color.WHITE));
            if (url.startsWith("about:")) {
                return;
            }
            List<Long> tsList = times.get(url);
            if (tsList != null) {
                Log.d(TAG, "onPageStarted: already ready seen " + url);
                tsList.add(System.currentTimeMillis());
            } else {
                tsList = new ArrayList<>();
                times.put(url, tsList);
                tsList.add(System.currentTimeMillis());
                view.loadUrl("javascript:" + StyleJsUtils.getStyleSwitcherJs());
                applyStylePref();
//                try {
//                    timer.schedule(applyStylePref, 0, 20);
//                } catch (IllegalStateException ex) {
//                    Log.w(TAG, "Failed to schedule applyStylePref in view " + view.getId(), ex);
//                }
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            Log.d(TAG, "onPageFinished: " + url);
            if (url.startsWith("about:")) {
                return;
            }
            List<Long> tsList = times.get(url);
            if (tsList != null) {
                long ts = tsList.remove(tsList.size() - 1);
                Log.d(TAG, "onPageFinished: finished: " + url + " in " + (System.currentTimeMillis() - ts));
                if (tsList.isEmpty()) {
                    Log.d(TAG, "onPageFinished: really done with " + url);
                    times.remove(url);
                    applyStylePref.cancel();
                }
            } else {
                Log.w(TAG, "onPageFinished: Unexpected page finished event for " + url);
            }
            if (view.getSettings().getJavaScriptEnabled()) {
                // Initialise the dictionary switcher, then apply the saved style. setStyle()
                // reapplies the WordWise palette after the dictionary CSS has finished.
                view.evaluateJavascript(
                        StyleJsUtils.getStyleSwitcherJs() + ";$SLOB.setStyleTitles($styleSwitcher.getTitles())",
                        value -> applyStylePref());
            }
            view.setVisibility(WebView.VISIBLE);
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            super.doUpdateVisitedHistory(view, url, isReload);
            if (onHistoryChangedListener != null) {
                onHistoryChangedListener.run();
            }
        }

        @Nullable
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (uri.isRelative()) {
                return null;
            }
            String host = uri.getHost();
            if (host == null || host.toLowerCase(Locale.ROOT).equals(LOCALHOST)) {
                return null;
            }
            if (allowRemoteContent()) {
                return null;
            }
            return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(EMPTY_BYTE));
        }

        @Override
        public boolean shouldOverrideUrlLoading(@NonNull WebView view, @NonNull WebResourceRequest request) {
            Uri uri = request.getUrl();
            Log.d(TAG, String.format("shouldOverrideUrlLoading: %s (current %s)", uri, view.getUrl()));
            String scheme = uri.getScheme();
            String host = uri.getHost();

            if (isExternal(uri)) {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, uri);
                getContext().startActivity(browserIntent);
                return true;
            }

            String fragment = uri.getFragment();
            if (fragment != null) {
                Uri current = Uri.parse(view.getUrl());
                Log.d(TAG, "shouldOverrideUrlLoading URL with fragment: " + uri);
                if (scheme.equals(current.getScheme()) &&
                        host.equals(current.getHost()) &&
                        uri.getPort() == current.getPort() &&
                        uri.getPath().equals(current.getPath())) {
                    Log.d(TAG, "NOT overriding loading of same page link " + uri);
                    return false;
                }
            }

            if (scheme.equals("http") && host.equals(LOCALHOST) && uri.getQueryParameter("blob") == null) {
                Intent intent = new Intent(getContext(), ArticleCollectionActivity.class);
                intent.setData(uri);
                getContext().startActivity(intent);
                Log.d(TAG, "Overriding loading of " + uri);
                return true;
            }
            Log.d(TAG, "NOT overriding loading of " + uri);
            return false;
        }
    }
}
