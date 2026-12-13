# Deshboard AI — Plan v0.6.2 (Round 15, 13 Dec 2026)

Base: 0.6.1 (commit 2b03f02). Build sirf Termux me (`./build-termux.sh`). Tavily key aur LLM import ko haath nahi lagaya.

## Chat se mile bugs
| # | Kya hua | Wajah (code me) | Fix |
|---|---|---|---|
| R15-1 | "Pokemon ke kitne session hai" -> "game me check karna padega, kya aap kisi specific game ke baare me pooch rahe ho?" | "kitne season / episode / part" ko `Need` taaza fact nahi maanta tha; "session" (season ka typo) alag; model ne ulta sawal poochh diya | `Need.COUNT`: ab search hota hai ("how many pokemon seasons 2026"); `Polish.deflects`: "aapko check karna padega" / "kya aap kisi specific..." par app khud search chalata hai |
| R15-2 | "Anime ke bade me" -> general jawab | ye pichle sawal ka adhura hissa tha, par alag message ki tarah liya gaya | `Follow.clarify`: pichle sawal se jodkar ("Pokemon ke kitne session hai anime") search / jawab |
| R15-3 | Error screenshot: "Input token ids are too long ... 11527 >= 4096" (raw error dikha) | (a) files ke text ke saath photo / frames ke token gine nahi jaate the; (b) window 6144 maani jaati thi, par engine 6144 par start na ho to 4096 par chalta hai; (c) is error ko "overflow" pehchana nahi gaya, isliye raw dikha; (d) retry sirf history hatata tha, files nahi | `web/Budget.kt`: window asli me gini jaati hai (`Llm.ctxTokens`), files ko bacha hua hissa milta hai, jo na aaye wo bhejne se pehle kaata jata hai, overflow par 2 retry (bina history, phir aadha text bina photo), saaf error (kitne token / limit) aur jawab ke neeche "kaata gaya" note |
| R15-4 | "Crash log me kya hai samjhao" -> reason / status / rssMB ka galat matlab, "IT professional ko dikhao" | app ka apna exit record (`App.kt`) model ko bina matlab ke diya gaya | `web/LogDecode.kt`: Android ke reason codes app khud decode karta hai (3 = LOW_MEMORY, 4 = CRASH ...); sirf aisi file aur "samjhao" jaisa sawal ho to jawab app khud deta hai |
| R15-5 | "Ye project dekho audit karo bug find karo" -> sirf AUDIT_REPORT.md padhi, baaki ka andaaza ("bug potential") likh diya | zip ka text aage se kata jata tha: pehli file poora budget kha leti thi; model ko bataya nahi gaya ki baaki nahi padha | `DocText.fitZip`: har file ko barabar hissa; prompt me "poori file nahi, andaaza mat likho"; jawab ke neeche `Atts.coverage` ("zip me 14 files thi, 4 ka text padha") |
| R15-6 | Har jawab "Shahnawaz, ..." se shuru | system prompt me naam bata kar use rokna nahi bataya | prompt: naam sirf greeting me |
| - | "Image padhe sakte hoo" | bug nahi: photo padhna theek chala (error screenshot sahi padha) | - |

## Is chat ke record se (crash-1797109424538.txt, Downloads/DeshboardAI)
- 12 Dec 22:26 aur 13 Dec 01:39: LOW_MEMORY (phone ki RAM kam padi, Android ne app band kiya), 13 Dec 01:51: CRASH (reason 4).
- CRASH ki error line is file me nahi hai (stack trace nahi mila), isliye uski wajah abhi pata nahi.

## Kaam baaki hai?
Plan v0.6 / v0.6.1 ka code kaam baaki nahi. Bacha hua:
- [ ] Phone par test (adb offline): Round 13 + 14 + 15 (BUG_REPORT "Round 15").
- [ ] Nahi pata: "11527 token" kis cheez se bana tha (project zip, ya zip + photos). `IMAGE_TOKENS = 400` andaaza hai; phone par vision wale model se naap kar sahi karna.
- [ ] Reason 4 CRASH ki line: agla crash aaye to `crash-*.txt` me stack aana chahiye; na aaye to `App.kt` ka handler dekhna padega.
- [ ] Jaan-boojhkar chhota: `Need.COUNT` sirf season / episode / part / movie jaise shabdon par; `Follow.clarify` Hinglish "X ke baare me / liye" form par.

## Status
- [x] code (Budget, LogDecode, Need, Follow, Polish, DocText, AttModel, Llm, MainActivity)
- [x] tests: 140 pass, 5 network skip, 0 fail (Round15Test 10 naye)
- [x] build 0.6.2 (versionCode 23)
- [ ] phone par UI test
