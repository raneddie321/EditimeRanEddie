# RanEddie ID

Audited raneddie321/Kaki bc28a078, raneddie-id/INTEGRATION.md path C, game-auth, game-token, connect, code, token and me. No Kaki changes made. Clerk at clerk.raneddie.com owns registration, browser sessions, OAuth, recovery and profiles. No Editime OAuth client or Clerk key. Browser approval binds a ten-minute signed code to S256. Exchange gives an HMAC game token with Clerk sub, app and per-product version. GET /api/game/me checks account and connection and returns id, username and imageUrl. Sign out locally removes credentials. Disconnect through the Account Center to revoke access. Current Kaki increments version on each connection so a second login invalidates the first. For concurrent devices use a stable version until revocation and single-use code storage upstream.

Before enabling Android login, deploy these edits in Kaki under raneddie-id via the identity team's review process.

* Add editime to GameApp in lib/game-token.ts and connectedProducts in lib/game-auth.ts.
* Register editime with name Editime and returnUrl editime://raneddie in app/connect/page.tsx GAMES. Allow editime in app/api/game/code/route.ts and the product version branch in app/api/game/token/route.ts.
* Include Editime in product display and disconnect allowlists (app/account/page.tsx, app/api/account/products/route.ts and private profile migration as applicable). Keep existing RANEDDIE_GAME_SECRET and Clerk keys exclusively there. Verify approval, cancellation, wrong state, wrong verifier, disconnect and 401 on subsequent access. Never use another product ID.
