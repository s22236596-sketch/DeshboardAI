# Deshboard AI — Plan v0.6.0 (Round 13, 13 Dec 2026)

Base: 0.5.3 (commit 59e69d2, GitHub par push ho chuka). Build sirf Termux me (`./build-termux.sh`), GitHub par build nahin.

## Aapne kya maanga
1. Download cancel karne ka tareeka (button bhi, chat se bhi)
2. Play Store search, website search, websites use karna, ads
3. LLM Low / Medium / Max option dashboard par
4. Net search On/Off dashboard par bhi (Settings me bhi)
5. Camera, photo, video, zip, file attach — aur AI unhe padh sake
6. Claude app jaisa dashboard, icons, preview (bhejne se pehle aur baad), bahut saare attachments
7. Project audit, ye plan, bug fix

## Audit: kya mila
| # | Dikkat | Wajah (code me) |
|---|---|---|
| A1 | Download cancel nahin hota | `startDownload` job rakhta hi nahin; `Downloader` sirf thread interrupt dekhta hai jo coroutine cancel se nahin hota, isliye Stop button bhi AI ka download nahin rokta |
| A2 | Badi file (DownloadManager) ka card hamesha "chal raha hai" + tick | status dobara padha hi nahin jaata |
| A3 | .gguf download deta hai par app use chala nahin sakta, batata nahin | app sirf .litertlm chalata hai |
| B1 | Play Store search nahin | sirf ek link banta tha |
| B2 | Kisi ek website ke andar search nahin | `web_search` me site option nahin |
| B3 | Website app ke andar nahin khulti; Tavily key bina kuch search nahin | browser tha hi nahin |
| C1 | Home par message box nahin, web toggle sirf Settings me, mode option nahin | design |
| C2 | "Koi data bahar nahi jaata" likha hai jabki web on ho to query Tavily jaati hai | galat text |
| D1 | Sirf ek text file attach; photo/video/zip/pdf mana | picker sirf text MIME |
| D2 | Attach ki hui file follow-up sawal aur "Dubara banao" me gayab | content sirf pehle prompt me jaata tha |
| D3 | Model photo dekh sakta hai par app ne vision on nahin kiya | `visionBackend` set nahin. Test: Gemma 4 E2B ne shapes + text sahi padha (CPU ~25s) |

## Design (Claude app jaisa)
Composer (Home aur Chat dono par):

    [photo][video][file card] ->      (attach preview, side scroll, har ek par X)
    Message likho...
    (+)  (Web On)  (Medium v)              (mic) (send)

`+` sheet: Camera, Video, Photos, Files tiles; phir Web search switch, mode, Browser, Play Store search, Downloads, Saved prompts.

Bhejne ke baad: 1 photo badi; 2-4 photo 2-column grid; 5+ par 3-column grid aur "+N"; files cards. Tap = viewer / open.

## Modes
| | Low | Medium | Max |
|---|---|---|---|
| Jawab | chhota | normal | detail |
| Thinking | off | off | on |
| Purani chat yaad | kam | normal | zyada |
| Model ko photo | 2 | 3 | 4 |

Sab phone par hi chalta hai; Max me model wahi hai, bas zyada sochta hai isliye dheema.

## Kaam
1. `web/Transfers.kt` + Downloader: cancel; download bar; card par X; "download cancel karo" chat command; Stop se bhi ruke
2. `web/PlayStore.kt`, `web/Commands.kt` (plan me Sites.kt): Play Store search (bina key), site search, `web_search` me `site`
3. `Browser.kt`: app ke andar browser, basic ad block, browser se download bhi cancel-able
4. `web/Mode.kt` + `Llm.kt`: modes, thinking, vision
5. `Attach.kt`, `web/DocText.kt` (plan me Docs.kt): camera/photo/video/pdf/zip/docx/text padhna
6. `Composer.kt`: naya dashboard aur previews
7. Unit tests, `./build-termux.sh`, commit, GitHub push

## Seemayein (saaf baat)
- Video se sirf kuch frames dekhta hai, awaaz nahin sunta
- Audio file ka content nahin padhta
- PDF ke pehle 3 page photo ki tarah padhta hai
- Qwen jaise text-only model photo nahin dekh sakte
- Ad block basic hai, har ad nahin rukega

## Status
- [x] code
- [x] tests / build (117 pass, 0.6.0 APK built)
- [ ] phone par UI test (adb offline hai, manual update ke baad)
