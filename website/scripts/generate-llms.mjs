import {readFile, writeFile} from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import sidebars from '../sidebars.js';
import config from '../docusaurus.config.js';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const locales = config.i18n.locales;
const siteName = config.title;
const taglines = {
  en: config.tagline,
  fr: "Exporter les données personnelles d'une personne (RGPD art. 15 et 20) depuis n'importe quel stockage",
};

const orderedIds = (items) =>
  items.flatMap((item) => (typeof item === 'string' ? [item] : orderedIds(item.items)));

const docsDirectory = (locale) =>
  locale === config.i18n.defaultLocale
    ? path.join(root, 'docs')
    : path.join(root, 'i18n', locale, 'docusaurus-plugin-content-docs', 'current');

const outputDirectory = (locale) =>
  locale === config.i18n.defaultLocale ? path.join(root, 'build') : path.join(root, 'build', locale);

const withoutFrontMatter = (text) => text.replace(/^---[\s\S]*?---\s*/, '');
const withoutComponents = (text) => text.replace(/^import .*$/gm, '').replace(/<LlmPrompt[\s\S]*?\/>/g, '');
const titleOf = (text) => /^#\s+(.+)$/m.exec(text)?.[1] ?? '';

async function readDocs(locale) {
  const ids = orderedIds(sidebars.docs);
  return Promise.all(
    ids.map(async (id) => {
      const markdown = await readFile(path.join(docsDirectory(locale), `${id}.md`), 'utf8');
      const body = withoutComponents(withoutFrontMatter(markdown)).trim();
      return {id, title: titleOf(body), body};
    }),
  );
}

async function generate(locale) {
  const docs = await readDocs(locale);
  const base = `${config.url}${config.baseUrl}${locale === config.i18n.defaultLocale ? '' : `${locale}/`}`;
  const index = [
    `# ${siteName}`,
    '',
    `> ${taglines[locale]}`,
    '',
    ...docs.map((doc) => `- [${doc.title}](${base}${doc.id === 'intro' ? '' : doc.id})`),
    '',
  ].join('\n');
  const full = [`# ${siteName}`, '', `> ${taglines[locale]}`, '', ...docs.flatMap((doc) => [doc.body, ''])].join('\n');
  await writeFile(path.join(outputDirectory(locale), 'llms.txt'), index);
  await writeFile(path.join(outputDirectory(locale), 'llms-full.txt'), full);
}

await Promise.all(locales.map(generate));
