/** @type {import('@docusaurus/plugin-content-docs').SidebarsConfig} */
const sidebars = {
  docs: [
    'intro',
    'quick-start',
    'concepts',
    {
      type: 'category',
      label: 'Configuration',
      items: ['configuration/datasets', 'configuration/sources', 'configuration/decryption'],
    },
    'api',
    'archive-format',
    'operations',
    'examples',
    'troubleshooting',
    'llm',
  ],
};

export default sidebars;
