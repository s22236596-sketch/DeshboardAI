# DeshboardAI — Bug Report (adb test, round 1)

- Date: 2026-12-12
- App: `com.deshboard.ai` v0.4.0 (versionCode 7), debug APK
- Device: Realme RMX3868, Android 16 (SDK 36), 1080x2400, 480dpi, 7.7 GB RAM
- Model used: `gemma-4-E2B-it.litertlm` (2.4 GiB, CPU backend)
- Method: adb (wifi) + uiautomator dump + screencap + logcat + dumpsys. Helper script: `tt/h.sh`, screenshots: `tt/*.png`
- Status: **round 1 adha hai**. Neeche "Pending tests" section me baaki kaam likha hai.

Legend: [CONFIRMED] = adb/screenshot par khud dekha. [SAVED-DATA] = purani chats.json me mila, dobara reproduce nahi kiya. [UNVERIFIED] = shak hai, confirm karna baaki.

---

## 1. Bugs / problems

### B1 — Fake internet claim [SAVED-DATA] — HIGH
Chat: "Aaj India me latest tech news kya ha internet se dekh kar batao".
AI ne likha "Internet check kar raha hoon... Right now, India mein sabse hot tech news yeh hai" aur generic points de diye (AI boom, 5G, EV) bina kisi source/link/tool-step ke. Matlab model ne search karne ka dikhawa kiya, asli search nahi hui (ya key na hone par bhi fake answer diya).
- Check karna: Settings me Tavily key hai ya nahi; key na ho to app ko saaf bolna chahiye "web search off/key missing", model ko "internet check kar raha hoon" nahi likhna chahiye.
- File: `files/chats.json` (chat id `b181d3617dbc`, `23326fc38717`).

### B2 — Reply text me glitch / merge [SAVED-DATA] — HIGH
Chat "Namaste bhai, apna naam batao..." me Fibonacci reply:
`"...taaki tum fully samajh jaaoSorry yaar! Main tumhare request ko process karne mein thodi error ho gayi."`
Do alag outputs bina separator ke jud gaye ("jaao" + "Sorry yaar!") aur reply ke andar fake "error" apology aa gayi. Shak: Stop/Continue/retry ya resume ka join logic (`startGeneration(resumeId, base)`).
- Reproduce karna baaki: Long reply -> Stop -> Continue, phir text me join point dekho.

### B3 — Regenerate aur Play icon par accessibility label nahi [CONFIRMED] — MEDIUM
AI reply ke neeche 3 icons hain. Sirf Copy par content-description hai. Regenerate (↻) aur ▶ par nahi hai (uiautomator me `content-desc=''`). TalkBack user ko ye buttons samajh nahi aayenge.

### B4 — Header/model card bahut jagah leta hai [CONFIRMED] — MEDIUM (UX)
Top bar + model card (logo, "gemma-4-E2B-it", "Loaded") lagbhag 330 px leta hai. Keyboard khula ho to chat ka visible hissa ~490 px hi bachta hai (screenshots `c05_reply.png`, `g01_gen.png`). Typing karte waqt reply padhna mushkil.
- Idea: scroll par model card collapse ho, ya keyboard khulne par chhota ho.

### B5 — Jump-to-latest button text ke upar overlap [CONFIRMED] — LOW
Upar scroll karne par gol "v" button screen ke beech me text ko dhak deta hai (`r02_up1.png`, `r03_up2.png`). Khali naye chat me bhi button accessibility tree me ("Latest message") maujood hai; dikh raha hai ya nahi — [UNVERIFIED], screenshot se confirm karna.

### B6 — Timestamp aur ticks galat/misleading [CONFIRMED] — LOW
- AI reply par time reply **shuru** hone ka dikhta hai (5:44 am) jabki reply 5:47 tak chali. Saved data me AI msg `time` = user msg `time` (+1 ms).
- User message par fake "✓✓" read ticks (WhatsApp jaisa) — local AI me iska matlab nahi hai.

### B7 — Duplicate chats [CONFIRMED] — LOW
`chats.json` me do chats ka title same: "Aaj India me latest tech news kya ha inter" (ids `23326fc38717`, `b181d3617dbc`). Drawer "Recent" me 4 me se sirf 3 chats dikhti hain (cap hai ya bug — [UNVERIFIED]).

### B8 — Logcat errors/warnings [CONFIRMED] — LOW/MEDIUM
- `WindowOnBackDispatcher: OnBackInvokedCallback is not enabled for the application. Set 'android:enableOnBackInvokedCallback="true"' in the application manifest.` (targetSdk 37, Android 16 par predictive back).
- Model load par: `No implementation found for void com.google.ai.edge.litertlm.NativeLibraryLoader.nativeCheckLoaded()`. Model phir bhi load ho gaya, par ye JNI mismatch ka signal hai.
- Native warnings: `litert_lm_loader.cc: Section not found: SP_Tokenizer (tf_lite_prefill_decode)` aur `ExecutorMetadataProto`.

### B9 — Performance / RAM / heat [CONFIRMED] — HIGH
Generation ke dauraan (prime-checker prompt):
- RAM: 7,569,032 K used / 7,721,280 K total, free ~150 MB. Swap ~3.9 GB used.
- App: ~356% CPU, RES ~1.2 GB, `dumpsys meminfo` TOTAL PSS ~1.75 GB, swap PSS ~866 MB.
- Temp: CPU/GPU ~61°C, Thermal Status 2. Battery temp ~37°C.
- Speed: 5171 char reply ~3.5 min (mere andaaze se ~6 tokens/sec).
- Regenerate ke 20 sec baad sirf 23 char aaye (`"Sure, main tumhare liye"`) — first token tak der lagti hai.
- Generation ke dauraan uiautomator dump 13 sec tak lag raha tha (system overloaded).
- Risk: lmkd se app/Termux kill ho sakta hai, background apps (Claude, WhatsApp, Chrome) pe asar.

### B10 — Import model storage me copy hota hai [CONFIRMED] — LOW (UX)
`files/modules/gemma-4-E2B-it.litertlm` = 2,588,147,712 bytes app storage me copy; wahi file `/sdcard/Download` me bhi hai (double 2.4 GB). UI size "2.4 GB" (GiB) dikhata hai jabki file manager 2.59 GB dikhata hai — units mismatch.

### B11 — "Loaded" status bahut jaldi dikhta hai [UNVERIFIED] — MEDIUM
Load tap ke 3 sec ke andar status "Loaded". Native heap tab sirf ~240 MB tha, aur pehle reply me kaafi der lagi. Shak: status UI me jaldi "Loaded" ho jata hai jabki asli init (mmap/warmup) pehle message par hota hai. Confirm: Load ke turant baad message bhejo, TTFT naapo.

### B12 — "Copy code" par in-app feedback nahi [CONFIRMED] — LOW
Copy kaam karta hai (system clipboard overlay me code dikha), par button/label "Copied" me nahi badalta.

### B13 — Reply instruction follow nahi hua [CONFIRMED] — LOW (model)
"2 line me batao" par 1 line ka reply mila. Model quality issue, app bug nahi — sirf note.

### B14 — AI "yaad rakhunga" claim [SAVED-DATA] — LOW
Chat me "Mera favorite color nila hai. Yaad rakhna." par AI ne "noted/Remembered!" bola. App me alag persistent memory nahi hai, sirf us chat ka context hai. User ko galat umeed milti hai.

---

## 2. Jo theek kaam kiya [CONFIRMED]
- App launch, cold start (~1.5 s), Home, bottom tabs, drawer.
- Modules: model list dikhta hai, Load -> "Loaded".
- Chat: send, streaming, Stop button dikhna, reply save hona.
- Reply quality: prime checker code sahi tha.
- Markdown: headings, bullets, inline code, code block (language label + "Copy code"), code block horizontal scroll.
- Back button: keyboard khula ho to sirf keyboard band hota hai, chat me hi rehta hai.
- Unit tests: `test.log` me `BUILD SUCCESSFUL` (Evidence/Calc/Gate/Urls/Cite/NetGuard tests).

---

## 3. Pending tests (baaki karna hai)

### Modules / import
- [ ] Import Module -> file picker (SAF) se `.litertlm` import; progress, cancel, duplicate naam.
- [ ] Galat file import (`.gguf`, `.txt`, 0-byte, adha download) -> error message saaf aata hai?
- [ ] `gemma-4-E2B-it-gpu.litertlm` load (GPU path) aur `gemma-4-E4B-it.litertlm` (RAM crash/OOM check).
- [ ] Unload, Delete, module detail screen, "More actions" menu.
- [ ] Load ke turant baad message (B11 verify), load ke dauraan app band/background.
- [ ] Filters: All / Loaded / Not Loaded.

### Chat
- [ ] Stop ke baad **Continue** (B2 reproduce), join point par text check.
- [ ] Regenerate ka result (t01/t02 screenshots abhi dekhe nahi), Edit message, Copy user message.
- [ ] Long-press menu.
- [ ] ▶ button kya karta hai (TTS?), mic (Voice input), Attach file.
- [ ] Bahut lamba prompt, khali message, emoji/Hindi/Devanagari input, copy-paste bada text.
- [ ] Context limit: 20-30 message ke baad reply, model yaad rakhta hai ya nahi.
- [ ] Do bar jaldi Send / Send + Stop spam (race condition).
- [ ] Chat delete, rename, search (top-right Search icon), Recent Chats screen, Saved Prompts, Quick Prompt.

### Web search (Tavily)
- [ ] Settings me key daalne ka field, "Test key" button, galat key ka error. **(Manual: user ko key daalni hogi)**
- [ ] Key ke saath "internet se dekh kar batao" -> sources, tool-step chips, images, download cards.
- [ ] Key ke bina same prompt (B1 verify).
- [ ] Offline/airplane mode me web search.
- [ ] "download mat karo" negation, URL sanitize, SSRF guard.

### Settings
- [ ] Hinglish toggle, streaming toggle, default module, font size, theme (dark/light/system).
- [ ] Clear history, storage section, About.
- [ ] Theme/font change ke baad app restart par persist.

### Lifecycle / stability
- [ ] Generation ke dauraan Home press, phir wapas aana.
- [ ] Generation ke dauraan screen rotate (landscape), split-screen / floating window.
- [ ] App swipe-kill ke baad chats/modules persist.
- [ ] Phone restart ke baad (RECEIVE_BOOT_COMPLETED, foreground service).
- [ ] Low RAM me load, `lmkd` kill logs, ANR check (`dumpsys activity` / logcat `ANR`).
- [ ] Notification / foreground service (FOREGROUND_SERVICE_DATA_SYNC) generation ke dauraan.
- [ ] Battery drain per 10 min generation, thermal throttling par speed.
- [ ] `dumpsys gfxinfo com.deshboard.ai` se jank/frame time (scrolling long reply).

### UI/UX vs mockups
- [ ] Original mockups (`design/mockups/*.png`) se screen-by-screen compare: Home, Sidebar, Chat, Modules, Module detail, Settings.
- [ ] Light theme me contrast, small text, font size max par overflow.
- [ ] Touch targets (>=48dp), icon alignment, status bar / navigation bar overlap.

### Security / manifest
- [ ] `exported` components, `allowBackup`, `debuggable`, cleartext traffic, permissions review (INTERNET, WAKE_LOCK, boot receiver ki zarurat).

---

## 4. Files
- Report: `~/DeshboardAI/BUG_REPORT.md`
- Helper: `~/DeshboardAI/tt/h.sh` (functions: `shot`, `dump`, `tap`, `tap_text`, `typ`, `watch`, `mem`, `batt`)
- Screenshots: `~/DeshboardAI/tt/*.png` (`c05_reply`, `d01_drawer`, `g01_gen`, `g02_gen`, `r01_end`, `r02_up1`, `r03_up2`, `k01_code`, `k02_copied`, `t01_regen_running`, `t02_after_stop`)
- Raw log: `~/DeshboardAI/tt/logcat_full.txt`
- Chat dump: `~/DeshboardAI/tt/chats_now.json`


---

# Round 2 (2026-12-12 ~14:00-15:00 IST) — LLM + Web search (Tavily)

Helper: `tt/ui.py` (texts/tap/ask/last/shot), `tt/run_w.sh <news|read|link|nodl|dl|dl2|ssrf1|ssrf2|ssrf3|calc|time|news2>`. Logs: `tt/w_log1..4.txt`, screenshots `tt/r2_*.png`.
Round 1 ke jo tests ho chuke the wo dobara nahi kiye.

## PASS
- Tavily key Settings: "Test key" -> `Plan: Researcher · credits used 11/1000`; galat key -> `Tavily key galat ya missing hai (401)`; Cancel par asli key safe; key secrets.xml me, backup se excluded.
- LLM: Load ~5s; load ke turant baad pehla message ~25s me sahi reply (B11 mostly theek: native init lazy hai par reply me problem nahi). Regenerate/Continue buttons ab labeled ("Dubara banao", "Aage likho").
- Images ("Taj Mahal ki photos"): step chip `Images: ...`, 4 images, collage gallery (+1) sahi render.
- News search (Bitcoin price): step chip, 5 sources, [1]-[5] citations sahi source se.
- Read page (example.com): `Reading example.com` chip + source chip.
- Download links (VLC apk): `Finding downloads` chip + download cards aaye, auto-download nahi hua.
- "download mat karo" (negation): koi file `/sdcard/Download` me nahi aayi.
- SSRF via tool: `http://localtest.me` (DNS -> 127.0.0.1) -> `Reading localtest.me` ERR, reply me "private/local address, security reasons" — guard kaam karta hai.
- Calculator: `123 * 45 + 6` -> chip `Calculating`, answer 5541 sahi.
- Time/date: reply 2:30 PM / Saturday 12 Dec 2026 = device time (sahi).
- Web toggle OFF (prefs `web=false`) aur Tavily key khali: model ne fake news nahi di, saaf bola "direct internet search nahi kar sakti" (B1 ka fake-claim wala hissa fix).
- Offline (`cmd connectivity set-package-networking-enabled false`): app crash nahi hua, step ERR dikha, fake news nahi aayi.

## FAIL / BUGS
### R2-1 — Direct file URL se download nahi hota [CONFIRMED] — HIGH
"https://www.w3.org/.../dummy.pdf ye file download kar do" aur "is link se file Download folder me save karo <url>" dono me model `find_downloads` (URL ko topic ki tarah) chalata hai -> koi card nahi, koi file save nahi (URL curl se HTTP 200 application/pdf hai). Reply me internal tool naam leak: "read_page se ... page_links se ...".
- Fix idea: find_downloads me agar input khud file URL hai (extension/Content-Type) to usi ko card banao; ya Gate me "download + direct file URL" -> download_file; user ko tool naam mat dikhao.
- `download_file` ka asli save (MediaStore Downloads/<SUBDIR>) abhi tak koi test se verify nahi hua.

### R2-2 — "VLC apk" par galat/risky download cards [CONFIRMED] — HIGH
Cards me `APKPure_1.01.5806_apkpure.com.apk`, `APKPure_3.20.84...`, `APKPure_3.20.82...` (APKPure installer apps, VLC nahi) aur reply me "VLC media player ka APK download link mil gaya" — misleading. Third-party store installers dikhana safe nahi.
- Fix idea: card filename/package ko query se match karo, unknown app-store installers filter karo, ya official source (videolan.org / f-droid / play) prefer karo.

### R2-3 — "link batao, download mat karo" par links text me nahi diye [CONFIRMED] — MEDIUM
Reply: "aapne kaha download nahi karna... links apne aap mil jayenge agar search karte hain". Cards attach hue (downloads list non-empty) par model ne user ko link batane se mana kar diya. Negation gate sirf download rokta hai, link dene se nahi.

### R2-4 — Fresh/live data ke liye purane cached pages [CONFIRMED] — MEDIUM
Bitcoin price: 48,181 se 81,516 USD tak 5 alag stale values, koi date nahi. Pichle news chat me bhi "October 12, 2026" ka page "aaj ki news" me aaya.
- Fix idea: price/news queries par `topic=news` + `time_range=day/week`, result date dikhao.

### R2-5 — Citation mismatch [CONFIRMED, purani chat 06:10] — MEDIUM
Redmi 15C item par [1] laga tha jabki wo source 4 (YouTube, Dec 2025) se tha.

### R2-6 — Read-page reply me tool header leak [CONFIRMED] — LOW
Reply me "Example Domain (example.com) - page 1 of 1" jaisa internal text.

### R2-7 — Web off / key missing par user ko hint nahi [CONFIRMED] — MEDIUM
Model bolta hai "internet search nahi kar sakti" par app "Settings me Web search on karo / Tavily key daalo" nahi batata. Offline par bhi reply "could not find any news" aata hai, "internet connection nahi hai" nahi (chip ERR hai par message vague).

### R2-8 — SSRF prompts model khud refuse kar deta hai, tool tak nahi pahunchta [NOTE] — LOW
`127.0.0.1:8080` aur `192.168.1.1` par model ne bina tool call ke mana kiya ("local network access nahi"). Guard `localtest.me` se verify ho gaya, par ye model-refusal hai, guard ka nahi.

### R2-9 — Keyboard send ke baad khula rehta hai [CONFIRMED] — MEDIUM
Send dabane ke baad keyboard band nahi hota (screenshot `r2_w1_small`). "keyboard dismiss after send" fix chahiye tha to adhura hai.

### R2-10 — Chhoti UI baatein [CONFIRMED] — LOW
- Empty chat text: "Jawab isi phone par banta hai, internet ki zarurat nahi." aur Home header "Offline · Local AI" web search on hone par bhi.
- Message ka pehla letter auto-capital ("Https://example.com").
- Chat title me URL wala message lamba/kata hua ban jata hai.
- Reply me gender/language mix (sakti/sakta, English+Hinglish) — model quality.

## Abhi tak NAHI hua (baaki)
- `download_file` ka asli save + progress + notification, aur "Download folder me hai" confirm.
- Multi-step agent chain (search -> read_page -> page_links -> next page), `/extract` wale bade pages, pagination ("aage padho").
- Hindi/Devanagari input (adb input text se type nahi hota), bahut lamba prompt, emoji.
- Tavily credit khatam/rate-limit (429) ka message.
- Round 1 ki pending list ke Modules import (SAF), lifecycle (rotate/Home/app kill/restart), Settings baaki toggles, mockup compare.


---

# Round 3 - fixes (v0.4.1, 2026-12-12)

Unit tests pass (`gradle :app:testDebugUnitTest`). New tests: PickTest, FreshTest, JoinTest, DirectUrlTest. Build: `./build-termux.sh` OK.

## Fixed
- R2-1 direct file URL download: w3.org returns 403 to a Chrome-like User-Agent, so the probe failed and no card appeared. Now Http retries once with a plain "compatible" UA on 403/406; links ending in a file extension still get a card when blocked (401/403/405/429); and when the user says "download" with a direct file link the app downloads it itself (Gate.directFileUrl + WebTools.downloadNow).
- R2-2 store installers (APKPure_ etc.): Pick.filter drops them; if nothing matches the query name no cards are shown and the model is told to point to the official site / Play Store / F-Droid.
- R2-3 "link batao, download mat karo": find_downloads result now has URLs and the model is told to write them in text.
- R2-4 stale prices/news: Fresh.plan (price/score/weather -> last day, news -> news topic); retry without date filter if empty; note when results have no date.
- R2-6 tool header leak: read_page header changed.
- R2-7 web off / key missing / offline: model is told it cannot browse and to turn on "Web search & read" + add Tavily key; offline error says there is no internet connection.
- R2-10: Home header text, empty-chat text, "Https://" auto-capital lowercased, chat title without URL.
- B2 Continue glitch: Join.merge (no glued words, "Sorry" replies not appended, repeated tail removed).
- B6: reply time = when reply finished; fake double ticks removed.
- B14 / B1: system prompt forbids "I will remember" and fake "I checked the internet".
- B4: model card hides while keyboard is open. B5: smaller see-through jump button at the right edge. B10: decimal GB sizes. B12: "Copied" feedback on Copy code. B8: enableOnBackInvokedCallback is set.

## Intentionally unchanged / limits
- R2-9 keyboard stays open after send: the original request "keyboard dismiss after send" was a bug (keyboard used to close on send). Current behaviour is intended. To close it instead, call keyboard?.hide() in the sendTick LaunchedEffect.
- B9 (RAM/heat/speed), B13, B11, R2-8, native/JNI warnings: hardware or model/library limits.
- R2-5 citation mismatch: model mistake; prompt now says cite the source the fact came from; Cite.clean still removes invalid numbers.
- B7: same first question gives same title (normal).

## Still to test on the phone
- download_file real MediaStore save, SAF import, rotate/Home/app-swipe lifecycle, Hindi input, Tavily 429 / out-of-credit message.


---

# Round 4 (2026-12-12 ~15:25-15:42 IST) - v0.4.1 web search torture test (ADHURA, user ne rukwaya)

Scripts: `tt/torture.py` (run 1) -> `tt/r4_run1.jsonl`, `tt/r4_run1.log`, `tt/r4_*.png`; `tt/torture2.py` (run 2, theek ki hui script) abhi poora nahi chala.
Run 1 ke kai tests script ki galti se invalid hain (neeche "Dobara karna hai").

## Setup
- 0.4.1 install: `adb install -r` FAIL (`INSTALL_FAILED_VERIFICATION_FAILURE`). User ne manually Update kiya (15:24). Agli baar bhi manual update hi.
- Source: private repo github.com/s22236596-sketch/DeshboardAI (release v0.4.1 me zip). GitHub par build nahi.

## PASS
- Offline (app ka network band): search step ERR, reply me saaf "internet connection nahi hai". (R2-7 offline hissa fix)
- "abhi kitne baje hain": sahi time/date (15:38, 12 Dec 2026), bina web search.

## Bugs mile
### R4-1 - Model nakli URL banata hai [CONFIRMED] - HIGH
"Delhi me aaj sone ka bhav": reply me `goodreturns.in/gold-price-in-delhi-today` aur `timesofindia.indiatimes.com/gold-price-today-in-delhi-12-dec-2026` diye; dono sources list me nahi hain (asli: `hindi.goodreturns.in/gold-rates/delhi.html`, `timesofindia.indiatimes.com/business/gold-rates-today/gold-price-in-delhi`).
- Wajah (code padhkar): `web/Tools.kt` `webSearch()` model ko sirf host deta hai (`Urls.host(h.url)`), poora URL nahi. Isliye link maangne/dene par model andaaze se banata hai.
- Fix idea: result me poora `h.url` do; reply ke jo URL evidence/user message me nahi hain unhe hatao (`Cite.clean` jaisa filter).

### R4-2 - Bitcoin price abhi bhi alag-alag / purana [CONFIRMED] - HIGH (R2-4 ka fix kaafi nahi)
Ek hi reply me $46,755.92, $47,446.79, $50,267.60; kisi ke saath date nahi.
- Fix idea (test karna baaki): price query par Tavily `topic=finance` ya koi seedha price source; bina date wale numbers ko "aaj ka" mat bolo.

### R4-3 - Citation galat source par [CONFIRMED] - MEDIUM (R2-5 abhi bhi)
Bitcoin reply: Investing.com wali price par [1] laga, jabki sources me [1]=bitget, [3]=investing.com.

### R4-4 - Cricket score search me football pages [CONFIRMED] - HIGH
"India cricket team ka latest match score" -> 5 sources me xscores/footlive ke football match aur ek aage ki date wala cricket page. Reply: score nahi mila.
- Shak: `Fresh.plan` "score" -> `general` + `day`. Fix idea: score query par `news` + `week`, query me team/sport rakho.

### R4-5 - "Top news" sirf 1 source se [CONFIRMED] - MEDIUM
Sirf `m.rediff.com/news` (listing page); teeno headlines usi se.

### R4-6 - Follow-up message send nahi hua [UNVERIFIED] - ?
News reply ke baad "aur detail" wala message: script ko Send button nahi mila (do baar). App bug hai ya script ki galti, pata nahi. Haath se ya torture2 se dobara check karo.

## Dobara karna hai (run 1 me invalid ya chale hi nahi)
Script jawab poora hone se pehle "done" maan leti thi aur app screen se hatne (user ne Claude khola) par taps fail hue.
- [ ] news_more (follow-up), weather, cricket (score dobara), person (OpenAI CEO)
- [ ] img, img_more, img_car, compare, shop
- [ ] read (wikipedia), read_next ("aage padho"), links, multi (python.org)
- [ ] dl_link (Termux) + card ka Download button, dl_wa, dl_vlc, dl_pdf, dl_png, dl_follow ("ab download karo")
- [ ] **download_file ka asli save abhi tak kabhi verify nahi hua** (`/sdcard/Download/DeshboardAI` folder bana hi nahi)
- [ ] fx, yt, fake (nakli product), dead link, 404 page, file:// url
- [ ] joke/code (search nahi honi chahiye), noweb ("search mat karo"), typo, two (do sawal ek saath)
- [ ] Pehle ke pending: Tavily 429/credit khatam, Hindi input, lifecycle, SAF import.

## Dobara kaise chalayein
- `cd ~/DeshboardAI; rm -f tt/STOP; python3 -u tt/torture2.py` (sab) ya `... torture2.py dl_pdf dl_png` (chune hue). Rokne ke liye `touch tt/STOP`.
- Test ke dauraan phone mat chhuo, koi aur app mat kholo. ~45 min lagte hain.
- `torture2.py` jawab ka pata `chats.json` se lagata hai; abhi tak ek bhi test poora karke verify nahi hui.


---

# Round 5 - poori chat audit (2026-12-12 ~17:00 IST, app 0.4.2 -> fixes in 0.4.3)

**Kaise kiya:** is round me adb se **koi test/tap/typing nahi** ki. adb se sirf app khola (`am start`), phir app ki saved chats (`files/chats.json`, 60 chats) read-only padhi aur `/sdcard/Download` ki file list dekhi. Har chat ka user message, AI reply, steps (search/read/files...), sources, images, download cards check kiye. Digest: `tt/digest2.txt`, raw: `tt/chats_now.json`.
Chat kis version ki hai wo save nahi hota: neeche jahan "0.4.1/0.4.2 me bhi" likha hai wo r4/r5 torture runs ki chats se mila.

## Pehle ke bugs ka status (chats se dekha)
- B1/R2-7 fake internet / web-off hint: **theek** (web off par saaf "search nahi kar sakti", offline par "internet connection nahi hai").
- B2 reply glue ("jaaoSorry yaar!", "liyeSorry yaar!"): chats #1 aur #4 purani (0.4.0) hain; 0.4.1 ke baad naya glue nahi dikha. Join.merge unit tests pass.
- B14 "yaad rakhunga": 0.4.1 ke baad dobara nahi (#46 me "sirf is chat tak valid" bola).
- R2-1 direct file download: **theek** - `dummy.pdf` ab asli me `/sdcard/Download/DeshboardAI/dummy.pdf` (13,264 bytes, 15:52) hai. "download_file ka asli save kabhi verify nahi hua" wala item **band**.
- R2-2 store installer: APKPure cards ab nahi aate (VLC/WhatsApp par "seedha link nahi mila" + Play Store/F-Droid suggestion).
- R4-1 nakli URL: 0.4.2 me hata diye gaye, par neeche R5-9 dekho (khali "(link confirm nahi hua)").
- R4-5 "top news" 1 source: 0.4.2 me 5 sources aaye (#38) - **theek**.
- R4-6 follow-up "Send nahi hua": galat tha. Follow-up message **send hua tha** (#25, #38 me user message hai), jawab isliye nahi aaya ki script ne agla test shuru karte hi New chat dabaya aur app ne jawab fenk diya -> neeche R5-1.

## Naye bugs (chats se)

### R5-1 - Chat chhodte hi jawab gayab, sawal bina jawab ke reh jata hai [CONFIRMED] - HIGH
Chats #25, #28 ("Delhi ka aaj aur kal ka mausam batao"), #38: user message hai, AI reply nahi. Wajah (code): `newChat()/openChat()` generation cancel karte hain, phir `messages.clear()`; cancel handler khali reply ko hata deta hai aur `finally { persistChat() }` ab nayi chat ko save karta hai. Stop dabane par bhi (jab text khali ho) khali reply hat jata tha aur sawal bina Regenerate ke reh jata tha.
- **Fix 0.4.3:** chat badalne se pehle `settleOnLeave()` (jo text bana hai wo save, khali ho to "⏹ Jawab beech me ruk gaya... Dubara banao" note); Stop par bhi wahi note; `finally` me persist sirf tab jab chat wahi hai. Note par Continue nahi aata, Regenerate aata hai.

### R5-2 - Dollar -> "rupaye" me Indonesian Rupiah mila [CONFIRMED] - HIGH
Chat #50 "aaj 1 dollar kitne rupaye ka hai ... 250 dollar ko rupaye me badlo": sources thecurrencycalculator / euro-to-dollar / sgd.to ne `1 USD = 18,133 IDR` diya; model ne wahi use karke 250*18133 = 45 lakh "rupaye" bataye.
- **Fix 0.4.3:** `Query.normalize`: rupaye/rupee/Rs/₹ + dollar/euro/... -> query me `INR Indian rupee` jodta hai (rupiah/IDR likha ho to chhedta nahi). System prompt me bhi "rupaye = INR".

### R5-3 - Purani date ke pages "aaj" ke jawab me [CONFIRMED] - HIGH
- #59 "aj delli ka temprature": sources abplive ke "25 Feb" wale purane pages -> "aaj ka temperature available nahi".
- #40 sone ka bhav: Facebook post "4 December 2026" aur alag-alag (Rs1,28,880 vs Rs1,60,300 /10g) numbers.
- #9 Bitcoin: Convex page "October 20, 2026"; #6 tech news: "october-12-2026" wala page.
- **Fix 0.4.3:** `Fresh.clean`: live sawal (price/weather/aaj-news) me result ki apni date (title/url/date/snippet ka shuru) 3-4 din se purani ho to hata do; tag/topic/page-N listing pages hata do; webhook.site / facebook / instagram / tiktok / pinterest / pastebin hata do (kam se kam 2 result bachne par). Agar saare dated result purane hon to tool model ko bolta hai "aaj ka taaza data nahi mila, purani value ko aaj ki mat bolo".

### R5-4 - Bitcoin / sona ka price alag-alag sources se (R4-2 ab bhi) [CONFIRMED] - HIGH
0.4.2 me bhi: #39 me $81,516 (Convex), $46,910 (crypto.com), $46,579, $48,181 ek hi jawab me; #26 me $46,755 / $47,446 / $50,267.
- **Fix 0.4.3:** paise/crypto/sona/forex ke sawal me `Fresh.prefer` sirf jaane-pehchane finance sites (coinmarketcap, coingecko, crypto.com, binance, coindesk, investing, goodreturns, livemint, economictimes, moneycontrol, ibja ...) rakhta hai aur max 3 hits deta hai. Aisi site na mile to top 3. **Phone par dobara dekhna baaki** (live price server par badalta hai).

### R5-5 - Do sawal ek saath: weather galat [CONFIRMED] - HIGH (galat jawab)
#60 "India ka capital aur wahan aaj ka mausam": ek combined search se tag/topic pages mile (timesbull `/tag/.../page/29`, economictimes `/topic/...`, mausam24 Mumbai) aur jawab "Delhi 100% baarish, 28.2°C" aaya (#42 me usi din 22°C/13°C partly sunny tha).
- **Fix 0.4.3:** listing pages filter (R5-3) + prompt: "do alag cheez poochi ho to web_search alag alag chalao".

### R5-6 - 404 page ko "padh liya" bata diya [CONFIRMED] - HIGH
#54 `python.org/ye-page-nahi-hai-123 padho` -> "Maine Python.org ka page padh liya... Python kya hai". `load()` 404 par bhi Tavily extract chalata tha jo home page de deta hai.
- **Fix 0.4.3:** HTTP 404/410 par seedha error "Ye page maujood nahi hai (HTTP 404)"; Tavily fallback sirf 401/403/429/5xx/khali page par.

### R5-7 - "ab isko download karo" par model mana karta hai [CONFIRMED] - HIGH
#35 (VLC): pehle "seedha link nahi mila", phir "Haan ab isko download karo" par "Main direct APK download nahi kar sakta, security reasons" - jhooti wajah; app download kar sakta hai.
- **Fix 0.4.3:** `Gate.followUpDownload`: chhota message jo piche ishara kare (isko/ye/ab/haan...) + "download" + pichle jawab me card ho -> app khud pehla card download karta hai. "WhatsApp download karo" jaise naye naam par nahi chalta. Prompt me bhi "downloads blocked nahi hain".

### R5-8 - Latest/naya model sawal me purana data [CONFIRMED] - MEDIUM
#30/#46: "iPhone aur Pixel ke latest models" -> iPhone 16 vs Pixel 10 (Dec 2026 me ye latest nahi), sources purane.
- **Fix 0.4.3:** `Fresh.plan`: latest/newest/naya -> `time_range=year`. (Model ki apni jaankari purani ho to limit rahegi.)

### R5-9 - "(link confirm nahi hua)" khali jagah [CONFIRMED] - MEDIUM
#37 "VLC ka official link yeh hai: (link confirm nahi hua)" - 0.4.2 ne nakli URL hataya par sentence adhura chhod diya; sources me videolan.org tha hi nahi.
- **Fix 0.4.3:** placeholder ke baad jawab me "(Asli links neeche Sources me hain.)" jodta hai. Poora fix (official site search) abhi nahi - OPEN.

### R5-10 - "Links dikhao" me menu/login links [CONFIRMED] - MEDIUM
#48: Wikipedia ke links me Main page, Random, Nearby, Create account, Log in, MobileOptions, donate.wikimedia.org...
- **Fix 0.4.3:** `Readable.isBoilerplate` filter (menu/account/legal/Special:/action=edit/returnto=/donate), duplicate hata, 15 tak.

### R5-11 - Page upar se aage nahi padha ("Aage padho") [CONFIRMED] - MEDIUM
#48: "Aage padho" par model ne sawal pooch liya, read_page(page=2) nahi chalaya. Read tool me pagination hai.
- **Fix 0.4.3 (prompt):** "aage padho/next" par same URL ka agla page padho. Model follow karega ya nahi - phone par dekhna baaki.

### R5-12 - Link maangne par sirf channel ka naam [CONFIRMED] - MEDIUM
#51 "youtube par lofi music ka link do" -> "Lofi Girl channel try karo", koi URL nahi; sources blog/SEO sites.
- **Fix 0.4.3 (prompt):** YouTube/video link ke liye `site:youtube.com` search, asli URL do. OPEN: model follow karega ya nahi.

### R5-13 - Snippet me value na ho to model "nahi mila" bol deta hai [CONFIRMED] - MEDIUM
#29/#41 cricket score (cricbuzz/espn sources the, jawab "score nahi mila"); #49 python.org latest version (sirf link diya).
- **Fix 0.4.3 (prompt):** snippet me exact value na ho to best result par read_page chalao. Code-level agent chain abhi nahi - OPEN/model limit.

### R5-14 - Model bina try kiye "access nahi kar sakta" [CONFIRMED] - LOW/MEDIUM
#53 (`thisdomaindoesnotexist98765.com padho`): koi tool step nahi, seedha "I cannot access that website".
- **Fix 0.4.3 (prompt):** link mile to hamesha read_page, chahe fake lage; tool ka asli error batao.

### R5-15 - Jawab ki bhasha/ling badalti hai [CONFIRMED] - LOW
Refusals English me (#14, #15, #53, #55) aur "sakti/sakta" mix (#21, #23, #52).
- **Fix 0.4.3 (prompt):** refuse/maafi bhi Hinglish me, aur apne baare me "main kar sakta hoon" (male) rakho.

### R5-16 - Chat title "padho" [CONFIRMED] - LOW
#53, #54: message sirf link + ek chhota shabd tha, title "padho" ban gaya.
- **Fix 0.4.3:** `Title.make`: link ho aur baaki text 12 akshar se chhota ho to "host + text" (jaise "thisdomaindoesnotexist98765.com padho").

### R5-17 - Termux apk: lamba signed GitHub URL aur nakli card [CONFIRMED] - MEDIUM
#34: reply me 400+ akshar ka `release-assets.githubusercontent.com/...?sp=r&sv=...&se=2026-12-12T11:24:17Z` (token + expiry) aur card `termux-apk-2026.apk` (termuxcommands.com ka, official Termux nahi).
- **Fix (tab se working tree me tha, ab 0.4.3 me):** card ka url asli file-extension wala link rakhta hai (redirected signed URL nahi); app files (apk/exe/msi/dmg) ke liye sirf trusted host (github, f-droid, videolan, python.org, termux.dev ...) ya jahan site ka naam query ke naam jaisa ho (`Pick.isTrustedApp`). Image link + "download" par app khud download karta hai (`Gate.directFileUrl` + `Readable.isImageUrl`), #33 wala "image download nahi kar sakta" band.

## Jo ab bhi OPEN / model-hardware limit hai
- Image count: #45 "6 images" maangi, 5 aayi aur jawab me "6 images" likha - model count bol deta hai (prompt me mana hai). LOW.
- Cricket live score / koi bhi value jo sirf JS page par ho - agent chain (search -> read_page) model par nirbhar (R5-13).
- Sources me kabhi kabhi SEO/AI-generated sites (grokipedia, digitaldefynd, derrick-app ...). Block nahi kiya, sirf trusted-finance ko prefer kiya (R5-4).
- Hardware: RAM/heat/speed (B9), ek jawab 50-130 sec. Native JNI warning (B8).
- #20 chat "kar batao": message adb typing me kat gaya tha (test script ka issue), app bug nahi.
- Citations galat [n] (R2-5/R4-3) - model ki galti; `Cite.clean` sirf invalid number hatata hai.

## Phone par dobara dekhna baaki (0.4.3 install ke baad, haath se)
1. Jawab aate waqt "New chat" / purani chat kholo -> purani chat me jawab ya "⏹" note rahe, sawal akela na ho.
2. "aaj 1 dollar kitne rupaye ka hai" -> INR rate aaye.
3. "python.org/ye-page-nahi-hai-123 padho" -> "page maujood nahi hai".
4. VLC apk link -> "ab isko download karo" -> `/sdcard/Download/DeshboardAI/` me file.
5. Bitcoin / sona / mausam -> numbers ek hi jaane-pehchane source se, aaj ki date ke saath.
6. Wikipedia "links dikhao" -> menu links na aayein.
7. Install: `adb install -r` verification fail karta hai -> manual Update (`/sdcard/Download/DeshboardAI-0.4.3-debug.apk`).

---

# Round 6 - v0.4.3 phone test (2026-12-12 17:58-18:15 IST, 17 min)

**Kaise kiya:** sirf Round 5 ki "Phone par dobara dekhna baaki" list, adb se (`tt/torture3.py`, 20 min cap). Net-search key aur LLM import ko haath nahi lagaya. Results `tt/r6.jsonl`, log `tt/r6.log`, screenshots `tt/r6_*.png`. Jawab ki sachchai maine alag web search se bhi match ki.

## PASS
- **R5-1 chat chhodna:** jawab ke beech "Naya Chat" dabaya -> purani chat me sawal akela nahi raha, "⏹ Jawab beech me ruk gaya... Dubara banao" note save hua. (Sirf "abhi text khali" wala case test hua; aadha text aa chuka ho wala case nahi.)
- **R5-2 dollar -> rupaye:** INR aaya (1 USD = 92.65), calc tool chala, 250 USD = 23,162.50 INR. Bahar se match: USD/INR 7-8 Dec ko 92.6-93.0 (HDFC Sec, BookMyForex) - **sahi**.
- **R5-6 404 page:** `python.org/ye-page-nahi-hai-123` -> read step error, "page nahi mil raha". Ab "padh liya" nahi bola.
- **R5-10 links dikhao:** Wikipedia India ke 14 asli content links (South Asia, Indian Ocean, Pakistan...), menu/login/donate links nahi.

## BUGS (naye)

### R6-1 - Bitcoin ka galat price [CONFIRMED] - HIGH
App ne bola **$77,455.91 (+3.42%)** (LBank se). Asli: 8-10 Dec ko ~**$48,000-51,000** (Fortune 9 Dec $48,740; CoinGlass 10 Dec $50,745; $77k to November ka level tha). Sources: kucoin news, **youtube.com/watch** video, lbank.com/hi/price/bitcoin (purana snapshot).
- Wajah: R5-4 ka `Fresh.prefer` trusted finance site na milne par top-3 le leta hai, isme video aur purana exchange page aa gaye. Price sawal me date check nahi hua.
- Fix idea: price/crypto/gold/forex me YouTube/video/news-insight hatao; trusted site na mile to 2nd search `coingecko OR coinmarketcap bitcoin price`; result ki date na ho to "confirm nahi hua" bolo, number mat do.

### R6-2 - Mausam ke jawab me mausam hi nahi [CONFIRMED] - HIGH
"Delhi ka aaj aur kal ka mausam batao" -> koi temperature nahi. 2 sources = **ek hi Jansatta article** (lite + full duplicate), page "29 April" ka (purana) - `Fresh.clean` ne nahi hataya. Phir model ne likha "Main is link ko read kar raha hoon. **Thoda time do.**" aur ruk gaya - read_page step chala hi nahi (steps me sirf search). Asli: 12 Dec ko halki baarish/mist, min ~9-12 C (IMD, BusinessToday).
- Fix idea: date check content ke andar bhi ("29 April" jaisa) ; lite/amp duplicate hatao; snippet me value na ho to **code se** top result par read_page chalao; "Thoda time do / main read kar raha hoon" wale final jawab ko tool call ke bina rok do.

### R6-3 - "ab isko download karo" par ab bhi jhooti inkaar [CONFIRMED] - HIGH
Turn 1 "VLC media player apk download link do": koi card nahi, "seedha link nahi mila". Turn 2 "haan ab isko download karo": **"main koi file download nahi kar sakta"** (jhooth), koi tool step nahi, `/sdcard/Download/DeshboardAI/` me sirf purani dummy.pdf.
- R5-7 ka `Gate.followUpDownload` tabhi chalta hai jab pichle jawab me card ho. Card na ho to model ka inkaar waisa hi.
- Card wala follow-up asli me verify **nahi ho paya** (VLC par card hi nahi aaya). Dobara: aisa prompt lo jisme card aaye (jaise dummy pdf link), phir "ab isko download karo".
- Fix idea: card na ho to bhi follow-up download par `find_downloads` chalao ya prompt me "download kar sakta hoon, link dhoondh kar" ; "main file download nahi kar sakta" jaisa vakya block.

### R6-4 - Sone ka bhav: aaj ka rate nahi mila, sources galat [CONFIRMED] - MEDIUM
Sources: livehindustan + jansatta "**sawan ke pehle din** sone ka bhav" (Sawan = July ka purana page). Jawab: "12 Dec ka rate confirm nahi" + 3 Dec ₹1,30,188.30 aur 1 Dec ₹1,26,620 - ye dates/numbers sources se main match nahi kar paya (5paisa me 3 Dec = ₹1,26,850), shak hai ki mismatch/banaye hue hain. Asli 10 Dec ka Delhi 24K = ~₹1,31,230 /10g (Hans India, GoodReturns) - ye pages maujood the.
- "Maine confirm nahi kiya" bolna theek tha, par search quality kharab. Fix idea: query me "10 December 2026" / goodreturns, purane "sawan/festival" pages hatao, jawab me sirf wahi number do jo source ke text me mile.

### R6-5 - Har jawab ke shuru me faltu/ulta vakya [CONFIRMED] - MEDIUM
fx, btc, gold, weather, dl_follow, read, links - sab me pehla vakya "Main kar sakta hoon." / "Main search kar deta hoon." / "Hello! Main aapki help kar sakta hoon." / "Main ... bata sakta hoon." dl_follow me to "Main kar sakta hoon. Mujhe seedha link nahi mil raha" (ulta). 
- Fix: prompt me "seedha jawab se shuru karo, 'Main ... sakta hoon' wali bhoomika nahi" ya post-process me pehli aisi line hata do.

### R6-6 - Wikipedia India padhne par galat fact [CONFIRMED] - MEDIUM
"India ... area ke hisaab se **sabse bada** aur sabse zyada logon wala" - galat: area me **7th** (app ke apne links jawab me "seventh-largest country by area" dikha). Religion list me "Jainism" **do baar**. Baaki points (capital, languages, 79.8% Hindu) theek.
- Model/summary quality; fix idea: prompt "page ke text se bahar ke fact mat jodo, jo likha hai wahi batao".

### R6-7 - 404 par "Main isse aur search karke dekhta hoon" [CONFIRMED] - LOW
p404 ka jawab "search karke dekhta hoon" bolta hai par koi search nahi chalti. Wording: ya to search chalao ya mat bolo.

## Test script note (app bug nahi)
- `read` test me pehli koshish "no send button" (URL typing), script ke retry se send ho gaya.

## Abhi bhi baaki (time cap ya haath se)
- Leave-chat jab aadha text aa chuka ho; "Aage padho"; download card ka button + file save (card wala case); Bitcoin/sona ka dusra try.

## Saransh
PASS 4 (R5-1, R5-2, R5-6, R5-10) | FAIL 3 HIGH (R6-1 BTC, R6-2 mausam, R6-3 download follow-up) | 3 MEDIUM (R6-4 gold, R6-5 faltu shuru vakya, R6-6 Wikipedia fact) | 1 LOW. Sabse bada masla: **live-data sawalon (price/mausam/sona) me search results purane ya galat page par aate hain** aur model ke paas koi code-level fallback (read_page chain) nahi hai.

---

# Round 7 - Round 6 ke fixes (v0.4.4, 2026-12-12 ~19:40-20:30 IST)

Audit: code padh kar + unit tests + asli network test (Termux se). **Phone par app ke andar abhi test NAHI hua.**

## Fixed
- **R6-1 Bitcoin galat:** crypto price ab CoinGecko live API se (`web/Live.kt`). Test me $47,981, data time ke saath.
- **R6-2 Mausam:** Open-Meteo live API (aaj/kal/parso). Lite/AMP duplicate sources hataye.
- **Dollar/rupaye:** ExchangeRate-API (rate din me ek baar update hota hai).
- **R6-3 Download follow-up:** card na ho to app pichle sawal se file khud dhoondhta hai; ek hi file ho to save karta hai, warna cards. Model se poochha hi nahi jata. APK na mile to F-Droid fallback (arm64 build chunta hai).
- **R6-4 Sona:** asli wajah - code "sona" pehchanta tha, "sone" nahi. Ab dono; sirf dated rate sites; page se aaj ki rate lines model ko di jati hain.
- **R6-5 Faltu shuru vakya:** wajah system prompt ka example "main kar sakta hoon" tha - hataya, aur `web/Polish.kt` bacha hua opener kaat deta hai (sirf web-tool wale jawab).
- **R6-6 Wikipedia fact:** read_page instruction sakht + temperature 0.5 -> 0.3. Model limit hai, pakka fix nahi.
- **R6-7 Jhoothe vaade:** "read kar raha hoon / thoda time do" final jawab se hat jate hain.

## Audit me mile naye bugs (fixed)
- **A1** "ab WhatsApp download karo" pichla (dusri app ka) card download kar deta tha. HIGH.
- **A2** Date regex "22 market" ko 22 March, "5 jankari" ko 5 Jan samajhta tha - taaze pages hat sakte the. MEDIUM.

## Naye network calls
api.open-meteo.com, geocoding-api.open-meteo.com, api.coingecko.com, open.er-api.com, f-droid.org, search.f-droid.org (sab bina key; sirf shehar/coin/currency/app naam jata hai).

## Phone par test karna baaki
1. "Delhi ka aaj aur kal ka mausam" 2. "Bitcoin ka aaj ka price" 3. "Delhi me aaj sone ka bhav"
4. "VLC apk download link do" phir "haan ab isko download karo" 5. "https://en.wikipedia.org/wiki/India padho, 5 points"
- f-droid.org kabhi bahut slow hota hai (test me timeout bhi aaya); retry lagaya hai.

---

# Round 8 - v0.4.5 (code fix only, phone test NAHI hua: adb band)
- Model "internet search nahi kar sakta" bole to app khud search karke dobara jawab banata hai.
- Khaali/adhuri download ab save nahi hoti.
- "is image ko download karo <link>" app khud karta hai.
- "I cannot directly download" bhi pakda jata hai.
- OPEN: chat se nayi file banakar save karne ka tool app me nahi hai.

---

# Round 9 - v0.4.9 (user ka 2B + 4B chat test, 2026-12-12 ~22:00 IST)

Code audit + unit tests (88 pass, 0 fail, 3 live-net skipped). **Phone par app ke andar abhi test NAHI hua (adb offline).**

User ke chat me dikhe bugs aur unka haal:
| Bug | Haal |
|---|---|
| "Termux dwonlod ksro" par generic jawab + unofficial site | 0.4.8: typo fix + app khud Termux ka GitHub arm64 APK link/download deta hai (verify: phone par baaki) |
| "3 no line file me save kar do / GitHub line pe le jao" par "nahi kar sakta" | 0.4.8: Actions.fromReply (save + browser open) (phone par baaki) |
| "10 baje khana khana hai yaad rakhna" par koi jawab nahi | 0.4.8: Clock app alarm (22:00 test pass); phone par baaki |
| "Status Code: 8 ... context window 4096" | 0.4.8: window 6144 + history trim. **0.4.9:** E4B (>3GB file) ke liye 5120 (RAM), overflow par ek baar bina purani history retry, phir bhi na chale to Hinglish me saaf message |
| "Mera naam shahnawaz hai yaad rakhna" - model jhootha "yaad rakhunga" | **0.4.9:** app khud naam save karta hai (Profile naam), system prompt me naam jata hai, alarm nahi banta |
| BTC/sona/share market, "weekend par rate nahi badalte" | BTC (CoinGecko) pehle se live. **0.4.9:** Sensex/Nifty/Bank Nifty/Nasdaq/"share market" Yahoo Finance chart API se live (keyless). Sona abhi bhi web search + page se (R6-4) |
| Gemma/download link "AI ne nahi diya" jaisa lagta tha | **0.4.9:** app ke jawab ab "Ye lo X ka official download link:" se shuru hote hain aur line-by-line aate hain (streaming on ho to) |

## Phone par test karna baaki (0.4.9)
1. E2B aur E4B dono: lamba chat (15+ msg) -> koi "Status Code 8" nahi aana chahiye; E4B load hone par RAM crash to nahi (window 5120).
2. "Mera naam Ali hai yaad rakhna" -> naam badla; "mera naam kya hai" -> Ali.
3. "Sensex aur nifty kitna hai", "share market ka haal" -> Yahoo wali lines, data time ke saath.
4. "Termux download karo" -> link + download shuru; "3 no line save karo" / "github link pe le jao".
5. "Mujhe 10 baje khana yaad rakhna" -> Clock me alarm.
6. Sone ka bhav (R6-4) ab bhi unverified.

## Round 10 (13 Dec) - link / download page (0.5.0, versionCode 17)

User chat: "Qwen ka 0.5b ka llm dwonlod link do" -> permission poochi; "Haa" -> sirf "check karta hoon"; "Karo" -> Replete fine-tune ka /blob/ link; "Dwonlod page" -> "kaunsa platform?".

Wajah aur fix:
- R10-1 4 se chhote message ("Haa") par tools off -> confirmation pichla sawal saath le jata hai (Gate.pending).
- R10-2 AI sawal/wada karke ruk jata tha, ya galat tool -> app finder chalata hai, jawab AI likhta hai.
- R10-3 app ka chipkaya vaakya "Seedhi file link mil jaye to..." hataya.
- R10-4 "dwonlod" jaisi spelling.
- R10-5 .gguf/.litertlm/.onnx/.bin file maane hi nahi jate the.
- R10-6 300 MB se badi file download nahi hoti thi -> Android DownloadManager.
- R10-7 Generic finder web/Hub.kt: Hugging Face + Ollama (models), GitHub releases (apps); download page + seedhi file; /blob/ -> /resolve/.
- R10-8 "gemma 3 1b gguf" par Gemma 4 ke link; "qwen download karo" ko APK samajhna.
- R10-9 AI link na likhe to app neeche jod deta hai.

Test: unit + live 97 tests, fail 0, skip 0. Live: Qwen/Llama/SmolLM/Gemma/Phi/DeepSeek/TinyLlama/Termux/NewPipe ke link HTTP 200.
Baaki: phone par asli chat test (adb band tha), badi file download phone par verify.

## Round 11 (13 Dec) - images, CPU, UI thread, background (0.5.1 + 0.5.2, versionCode 19)

User chat: net search ki image kabhi 1 dikhti, 2 kabhi nahi, kabhi sirf orange box; CPU cores check (slow cores par na chale); UI thread par bhaari kaam nahi (app crash), sab load background me; background service. Chat: "3D open world game dhundo" -> jawab, phir "Image ke saat batao" -> khaali reply.

Fix (0.5.1, pichle AI ne likha, 0.5.2 me audit ke baad pakka):
- R11-1 Orange box = fail hui image par letterColor('?'). Ab fail image grid se hat jaati hai, agli image aati hai; sab fail ho to ek line likhi aati hai.
- R11-2 Image fail ki wajah: 6 MB cap par file kat jaati thi, site ko Referer chahiye tha, SVG decode nahi hoti. Ab 12 MB cap, Referer, ek retry, SVG skip, 4xx par dobara koshish nahi, decode size bound (bahut badi image canvas crash na kare), ek saath max 3 image load, memory kam ho to cache saaf.
- R11-3 "Image ke saath batao": app pichle jawab ke sources ke naam se khud images dhoondhta hai (ImageRules, tools.imagesFor), model par nirbhar nahi, jawab khaali nahi aata.
- R11-4 AiService (foreground service + wakelock): model load, jawab, import, download ke dauran app background me jaye to Android process nahi maarta aur slow (background) cores par nahi dhakelta.
- R11-5 UI thread: chats.json ab background me padhi jaati hai (pehla frame nahi rukta); saves ek single writer se (do saath save se file kharab hone ka khatra khatam); unload model UI thread par nahi; jawab ka redraw har token ki jagah 80 ms me ek baar; gpuOnly() IO thread par.
- R11-6 Crash report: pichli baar app kyu band hua (crash/ANR/low memory + RAM) Downloads/DeshboardAI/crash-*.txt me.
- R11-7 (0.5.2, naya) StallWatch: main thread 3 s se zyada atka to uska exact stack stall file me, agli baar report me ("UI atka tha"). Isse pata chalega UI par ab bhi kya bhaari kaam hai.

CPU measurement (Termux, Gemma 4 E2B, 6 slow 2.0 GHz + 2 fast 2.6 GHz cores):
- free, 4 threads: prefill 72 / decode 7.4 tok/s
- sirf fast cores (6-7), 2 threads: 79 / 9.3
- sirf slow cores (0-5), 4 threads: 33 / 5.5 (aadhi speed)
- sirf slow cores, 6 threads: 44 / 6.2
Natija: slow cores par chale to prompt padhna ~2x slow. Thread count 4 theek (pichla bench: 2/4/6/8 me fark kam). App Kotlin se core pin nahi kar sakta; foreground service se Android ise background (slow-only) group me nahi daalta.

Test: 101 unit tests, fail 0, skip 5 (network wale). Build 0.5.2 OK.
Baaki (phone par): 0.5.2 install; image search se 3+ image; "Image ke saath batao"; model load ke baad app switch karke wapas; agar app atke to Downloads/DeshboardAI me stall-/crash- file bhejo.

## Round 12 (13 Dec) - purani yaaddasht se jawab + time / "kya kar sakte ho" (0.5.3, versionCode 20)

Trigger: "40k me achha phone" par Nothing Phone (2a) / Galaxy M34 / Nord CE 4 aaye (December 2026 me). Wajah: search karna hai ya nahi, ye 2B model par chhoda tha, jiski jaankari 2024 tak ki hai. Isi tarah model apne se time bata deta tha aur Termux "chalane" ka wada kar deta tha.

Pichle AI ki limit khatam hone par web/Need.kt aur web/Self.kt likhe gaye the par kahin juday nahi the, test bhi nahi the. Is round me:
- R12-1 web/Need.kt jodi (MainActivity.startGeneration me): phone / laptop / price / "best" / naye model / pm-ceo-jaise pad / live data wale sawal par ab APP khud pehle search chalata hai, model sirf results se jawab likhta hai (tool call band). Search fail ho to model ko batana padta hai, aur jawab ke neeche fixed note (NOTE_FAILED) jodta hai.
- R12-2 Model ka apna jawab agar 3 ya zyada product-model naam (Galaxy M34, Nord CE 4 ...) ginaye to app search chala kar dobara likhwata hai (how-to / code sawal aur "search mat karo" par nahi).
- R12-3 Internet band ya Tavily key nahi ho to jawab ke neeche fixed note: "ye jawab purani yaaddasht se hai".
- R12-4 System prompt me do chhoti line (Need.PROMPT, Self.PROMPT): model ki jaankari purani hai, aur wo Termux / phone control / PDF-PNG-DOCX-APK banana nahi kar sakta.
- R12-5 web/Self.kt jodi: "time batao" / "aaj kya din hai" ka jawab phone ki ghadi se app deta hai; "tum kya kya kar sakte ho", "termux control karo", "pdf bana do" ka fixed saccha jawab.
- R12-6 Need.kt me do sudhar: "match / result / score" aur "rate / cost" jaise shabd programming sawal ("regex match kaise kare", "api rate limit kaise handle kare") par search na chalayein (kaise / install / code jaise how-to par band). Pad-wale sawal ("india ka pm kaun hai") ke search me saal jodta hai.

Test: Round12Test 8/8, total 109 unit tests, fail 0, skip 0 (DSH_LIVE=1). Build 0.5.3 OK.

## Phone par test karna baaki (0.5.3)
1. "40k me achha phone batao" -> pehle "Internet par dhoondh raha hoon...", phir results wale 3-5 phone + [n] sources; koi purana model yaad se nahi.
2. Internet / Tavily key band karke wahi sawal -> jawab ke neeche "Taaza jaankari ke liye internet search chahiye tha..." note.
3. "abhi kitne baje hain", "aaj kya din hai" -> phone ki ghadi wala exact time.
4. "tum kya kya kar sakte ho", "kya tum termux chala sakte ho", "pdf bana do" -> fixed jawab (koi jhootha wada nahi).
5. "regex match kaise karte hain" / "python me list sort kaise kare" -> search na chale (seedha jawab).
6. "india ka pm kaun hai", "bitcoin price" -> search chale, live data sahi.
7. Pichli list (0.5.2): image search se 3+ image, "Image ke saath batao", app switch karke wapas, stall-/crash- file ho to bhejo.

## Round 13 (13 Dec) - attachments, mode, web toggle, browser, downloads cancel (0.6.0, versionCode 21)
Code: Composer (Home + Chat), PlusSheet (camera/video/photos/files, Web on/off, Low/Medium/Max, Browser, Play Store, Downloads, Saved prompts), attach tray + SentAttachments + AttViewer, Atts.prompt + vision load, follow-up "isme kya hai" purani file par, DownloadBar + DownloadsSheet + cancel (card X, chat "download cancel karo", Stop button), DownloadManager live status (A2), .gguf warning (A3), Commands.site (play store / youtube / github.com search + open), BrowserScreen + AdBlock, FileProvider, Home text fix (C2).
Build/test (Termux): ./build-termux.sh OK (build_054.log), unit tests 117 (5 skip network), 0 fail.
Fix: Commands.site("github.com kholo") ab sahi domain pakadta hai.
Plan me tha par alag naam se bana: web/Sites.kt -> Commands.kt, web/Docs.kt -> DocText.kt.

### Phone par test karna baaki (0.6.0) - adb offline
1. Home par composer + (+) sheet khulta hai? Web On/Off aur Low/Medium/Max chip badalte hain?
2. Camera photo -> preview -> send -> "isme kya hai?" (Gemma vision, ~25s CPU) -> follow-up bina dobara attach kiye
3. Video (frames), PDF (pehle 3 page), zip/docx/xlsx text, 5+ attachments ka "+N" grid
4. Download: card X, DownloadBar, chat "download cancel karo", Stop button, 300MB+ file ka status
5. .gguf download par warning aati hai?
6. "play store par X dhundo", "github.com kholo" -> Browser screen, ad block, "AI se poochho"
7. Crash/stall file: Downloads/DeshboardAI/crash-*.txt, stall-*.txt naya aaya to batao

## Round 14 (13 Dec) - chat se mile bugs (0.6.1, versionCode 22)
Detail aur wajah: PLAN_v0.6.1.md. Code: web/Adult.kt, web/Rights.kt, web/Follow.kt (naye), Commands (dekho/check, sakte ho), Self (list + sawal), Links.cleanStore, Tavily adult filter, MainActivity wiring.
Test (Termux): 130 unit tests pass, 5 skip (network), 0 fail; Round14Test.kt me chat ke asli jumle regression test hain. Build OK (build_061.log). Phone par abhi test nahi (adb offline).
Test me ek galti mili aur theek hui: "PUBG dekho playstore pe" ka query "pubg dekho" ban raha tha ("dekho" hatana tha).

### Phone par test karna baaki (0.6.1)
1. "Playstore pe search kar sakte ho" -> "Haan, ... kar sakta hoon" (search nahi chalna chahiye)
2. "PUBG dekho playstore pe" -> asli Play Store list (links ke ids tool wale), koi WeChat / galat id nahi
3. "Naruto ka ek episode dwonlod karo" -> chhota jawab + JustWatch link, koi download / bare links nahi
4. Koi bhi search ke baad "Ye kya hai" aur "jo link diye uski baat kya hai" -> pichle jawab ke baare me jawab, naya search nahi (status me "dhoondh raha hoon" nahi dikhna chahiye)
5. "kya kar sakte ho" -> list me Play Store, browser, attachments, cancel
6. Normal download ("vlc download karo", "python pdf download karo") ab bhi chalte hain

## Round 15 (13 Dec) - Pokemon / crash log / project audit chat (0.6.2, versionCode 23)
Detail aur wajah: PLAN_v0.6.2.md. Naye: web/Budget.kt, web/LogDecode.kt; badle: Llm (ctxTokens, fit, retry), Need (COUNT), Follow (clarify), Polish (deflects), DocText (fitZip), AttModel (coverage), MainActivity.
Test (Termux): 140 unit tests pass, 5 skip (network), 0 fail; Round15Test.kt. Build OK (build_062.log). Phone par abhi test nahi (adb offline).

### Phone par test karna baaki (0.6.2)
1. "Pokemon ke kitne session hai" -> search hota hai, seasons ka jawab aata hai (sawal wapas nahi)
2. Uske baad "Anime ke bade me" -> Pokemon anime ke baare me jawab
3. Crash log file attach karke "Crash log me kya hai samjhao" -> app ka jawab: LOW_MEMORY / CRASH ka sahi matlab
4. Bada zip (project) attach karke "audit karo" -> jawab ke neeche "Poori file nahi padhi: ..." aur jawab me andaaza nahi
5. Bahut saari photos / bada PDF ek saath -> "11527 >= 4096" wala raw error nahi aana chahiye (ya to jawab, ya saaf message)
6. Jawab ab "Shahnawaz," se shuru nahi hone chahiye
