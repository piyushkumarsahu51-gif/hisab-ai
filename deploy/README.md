# Running Hisab AI on a server

## Try it on your laptop first
1. Start Docker Desktop. Stop anything using ports 80 and 443.
2. In this folder, copy `.env.example` to `.env` and fill in DB_PASSWORD and HISAB_INVITE_CODE.
3. `docker compose -f compose.prod.yml up -d --build`
4. Open https://localhost (the certificate warning is normal on a laptop).
5. Stop with `docker compose -f compose.prod.yml down`

This uses a separate, empty database. Your dev data is not touched.

## On the server
1. A Linux server with Docker, and a domain whose DNS "A record" points to it.
2. Allow only ports 22, 80 and 443 in the firewall.
3. Get the code, set `DOMAIN` in `.env` to your domain, then run the command in step 3 above.

## Backups
- One is written to `deploy/backups/` at start and every 24 hours.
- **Copy them to another place.** A backup on the same server is lost with the server.
- Restore: `sh restore.sh backups/<file>.dump`. Practise this once before real use.

## Passwords
- Users change their own with the Password button.
- Forgotten: `sh reset-password.sh <mobile>`
- Changing a password does not sign out other devices. `docker compose -f compose.prod.yml restart backend` signs out everyone.

## AI
Without it, simple sentences and the form still work. To turn it on:

    docker compose -f compose.prod.yml --profile ai up -d
    docker compose -f compose.prod.yml exec ollama ollama pull <model>

Set AI_MODEL in `.env` to the same name. A large model needs a large server.

## Logs
`docker compose -f compose.prod.yml logs -f backend`
