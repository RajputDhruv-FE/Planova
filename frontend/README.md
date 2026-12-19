# Planova frontend

Run `npm ci` on a fresh checkout, then `npx --no-install playwright install chromium`. Start Vite with `npm run dev` and run the local quality checks with `npm run verify`. For live health verification, start Spring Boot separately and run `npm run test:e2e:live`.

See [Development](../docs/Development.md), [Architecture](../docs/Architecture.md) and [Testing](../docs/Testing.md). The temporary foundation routes must be removed or restricted before public release.
