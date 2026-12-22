// @ts-check
import {themes as prismThemes} from 'prism-react-renderer';

const [owner, repository] = (process.env.GITHUB_REPOSITORY ?? 'JlassiRAed/Habeas').split('/');

/** @type {import('@docusaurus/types').Config} */
const config = {
  title: 'Habeas',
  tagline: 'Export the personal data of a user (GDPR art. 15 and 20) from any data store',
  favicon: 'img/favicon.ico',

  future: {
    v4: true,
  },

  url: `https://${owner.toLowerCase()}.github.io`,
  baseUrl: `/${repository}/`,
  organizationName: owner,
  projectName: repository,
  trailingSlash: false,

  onBrokenLinks: 'throw',

  i18n: {
    defaultLocale: 'en',
    locales: ['en', 'fr'],
    localeConfigs: {
      en: {label: 'English', htmlLang: 'en'},
      fr: {label: 'Français', htmlLang: 'fr'},
    },
  },

  presets: [
    [
      'classic',
      /** @type {import('@docusaurus/preset-classic').Options} */
      ({
        docs: {
          routeBasePath: '/',
          sidebarPath: './sidebars.js',
          editUrl: `https://github.com/${owner}/${repository}/tree/main/website/`,
        },
        blog: false,
        theme: {
          customCss: './src/css/custom.css',
        },
      }),
    ],
  ],

  themeConfig:
    /** @type {import('@docusaurus/preset-classic').ThemeConfig} */
    ({
      colorMode: {
        defaultMode: 'light',
        respectPrefersColorScheme: true,
      },
      navbar: {
        title: 'Habeas',
        logo: {alt: 'Habeas', src: 'img/logo.svg'},
        items: [
          {type: 'docSidebar', sidebarId: 'docs', position: 'left', label: 'Documentation'},
          {type: 'localeDropdown', position: 'right'},
          {href: `https://github.com/${owner}/${repository}`, label: 'GitHub', position: 'right'},
        ],
      },
      footer: {
        style: 'dark',
        copyright: `Apache License 2.0. Built with Docusaurus.`,
      },
      prism: {
        theme: prismThemes.github,
        darkTheme: prismThemes.dracula,
        additionalLanguages: ['bash', 'yaml', 'json', 'java', 'sql'],
      },
    }),
};

export default config;
