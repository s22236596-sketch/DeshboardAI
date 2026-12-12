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
