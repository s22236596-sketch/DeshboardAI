# Deshboard AI — Plan v0.6.1 (Round 14, 13 Dec 2026)

Base: 0.6.0 (commit 592ea46). Build sirf Termux me (`./build-termux.sh`), GitHub par build nahin. Tavily key aur LLM import ko haath nahi lagaya.

## Chat se mile bugs
| # | Kya hua | Wajah (code me) | Fix |
|---|---|---|---|
| R14-1 | "Playstore pe search kar sakte ho" -> Play Store par "sakte ho" search ho gaya | `Commands.site`: "sakte", "ho" query ban gaye | Sawal (kar sakte ho?) ab command nahi; `Self` jawab deta hai. Naam ke saath ("pubg search kar sakte ho") to request hi hai |
| R14-2 | "PUBG dekho playstore pe" -> model ne khud links banaye (PUBG ka link WeChat ke app id par, BGMI ka galat id) | "dekho" search verb nahi tha, to message model tak gaya; `Links.clean` sirf tab chalta tha jab tools chale | "dekho / check" ab search hai jab site ka naam ho; `Links.cleanStore` har reply par: tool ne jo id nahi diya wo link hat jata hai |
| R14-3 | "Naruto ka episode dwonlod karo" -> sirf `[1] url [2] url ...` ka dher (pirate download articles) | model ne search results bina ek shabd ke paste kiye; koi gate nahi tha | `web/Rights.kt`: episode / movie / series aur cracked / mod / leaked file ki download nahi, legal jagah (JustWatch) ka link. `Follow.bareLinks`: sirf links wala jawab ab naam wali list ban jata hai |
| R14-4 | "Ye kya hai", "jo link diye uski baat kya hai" -> naya search "link" par, jawab me "secret hookup" aur explicit kahani | "link" shabd se `wantsLink` ne forced web search chalaya; adult hits ka koi filter nahi | `web/Follow.kt`: pichle jawab ke baare me sawal ab usi jawab + sources se, bina naye search ke. `web/Adult.kt`: Tavily hits / images / answer me adult content hat jata hai |
| R14-5 | "Anime d" par "Jawab beech me ruk gaya" | adhura message bheja, agla bhejte hi pehla ruka | bug nahi lagta; Stop dabaye bina aaye to batao |
| R14-6 | "Hindi language hai na" par "main Hinglish me baat karta hoon" | sawal ka matlab saaf nahi | kuch nahi badla (poochna padega: Devanagari me jawab chahiye?) |
| R14-7 | "kya kar sakte ho" ki list purani thi | `Self.CAN_LIST` me Play Store / browser / attachments / cancel nahi the | list aur model ke system prompt dono update |

## Kaam baaki hai?
Code me plan v0.6 ka koi hissa baaki nahi (7/7 bana). Sirf ye bacha hai:
- [ ] Phone par test (adb offline): Round 13 (composer, attach, mode, browser, download cancel) + Round 14 (upar ke 7 chat ke case). Test list: BUG_REPORT "Round 14".
- [ ] Purani APK 0.5.x / 0.6.0 `/sdcard/Download` se hatana (user bole to).
- [ ] Ye jaan-boojhkar chhota hai: `Rights` abhi sirf video (episode / movie / series) aur cracked / mod / leaked file par lagta hai, gaane / kitaab par nahi; JustWatch link India (`/in/`) ka hai; `Follow` Hinglish / English words par chalta hai, Devanagari me likhe sawal par nahi.
- [ ] R14-6: Devanagari me jawab ka option chahiye ya nahi (user se poochna).

## Naam badle (plan v0.6 vs asli files)
`web/Sites.kt` -> `web/Commands.kt`, `web/Docs.kt` -> `web/DocText.kt`.

## Status
- [x] code (Adult, Rights, Follow, Commands, Self, Links.cleanStore, MainActivity wiring)
- [x] tests: 130 pass, 5 network skip, 0 fail (Round14Test 14 naye)
- [x] build 0.6.1 (versionCode 22)
- [ ] phone par UI test
