# Habeas documentation

Docusaurus site, in English (default) and French. It is published on GitHub Pages by `.github/workflows/docs.yml`.

```bash
npm install
npm start                 # development server, English
npm start -- --locale fr  # development server, French
npm run build             # production build, both languages, plus llms.txt and llms-full.txt
npm run serve             # serve the build
```

- English pages: `docs/`. French pages: `i18n/fr/docusaurus-plugin-content-docs/current/`. Change both together.
- `LlmPrompt` (`src/components/LlmPrompt`) renders a block with a "Copy for your LLM" button.
- `scripts/generate-llms.mjs` writes `llms.txt` and `llms-full.txt` into the build, in each language.
- In GitHub, set **Settings → Pages → Source** to **GitHub Actions** once.
