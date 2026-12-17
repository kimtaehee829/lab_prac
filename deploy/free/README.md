# Free practice deployment

Vercel Hobby serves the frontend; this Windows PC runs Spring/MySQL and keeps uploaded images/documents. Cloudflare Quick Tunnel exposes only the separate loopback API on18082. Existing local API18080 and Vite5173 continue independently. No cloud DB/storage/paid service is created.

The PC, MySQL, API and tunnel must be running for API-backed pages to work. A restarted Quick Tunnel receives a new hostname, requiring an updated Vercel production BACKEND_URL and redeployment. There is no uptime guarantee. Existing accounts/passwords and local files are used without bootstrap/reset. The external API uses a separate Secure/HttpOnly __Host-HNVSESSION cookie and derives image URLs from the tunnel origin.

## Start and stop (from C:\hnvWeb)

```powershell
powershell -NoProfile -File .\deploy\free\start.ps1
powershell -NoProfile -File .\deploy\free\stop.ps1
```

These scripts do not install tools, change execution policy, delete data or create Vercel resources. `start.ps1` requires the official cloudflared executable under LOCALAPPDATA/HnVPractice, Java21 at the recorded install path, a built backend JAR and the existing private root.env. It validates recorded process ownership rather than killing unrelated processes. An unchanged state is reused; partial startup requires inspection. Logs/state are in backend/build/free-deployment and are ignored by Git. The initial setup used cloudflared2026.12.2 with the official release SHA2566957105acaf646bd45a85f651057bde93738a7124dc41d6324f8abfe530a7264.

## Vercel

Use the existing Hobby team, project hnv-lab-prac, GitHub kimtaehee829/lab_prac, root frontend, frameworkVite, build npm run build, outputdist. Set production BACKEND_URL to the current HTTPS tunnel origin. Do not activate Pro trials/add-ons or set preview to the production API. Existing vercel.mjs handles API rewrites and SPA paths.

Setup is awaiting Vercel's GitHub login connection. No deployment URL is claimed until a real build and external API/image/login/upload/download checks complete. Large external-rewrite uploads must be checked on this exact free path; Vercel Function limits do not by themselves determine external-rewrite behavior.

Official references: https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/ and https://vercel.com/docs/plans/hobby .
