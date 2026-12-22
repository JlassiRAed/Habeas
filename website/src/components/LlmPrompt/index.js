import React, {useState} from 'react';
import styles from './styles.module.css';

export default function LlmPrompt({title, prompt, copyLabel = 'Copy for your LLM', copiedLabel = 'Copied'}) {
  const [copied, setCopied] = useState(false);

  const copy = async () => {
    await navigator.clipboard.writeText(prompt);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div className={styles.card}>
      <div className={styles.header}>
        <strong>{title}</strong>
        <button type="button" className="button button--primary button--sm" onClick={copy}>
          {copied ? copiedLabel : copyLabel}
        </button>
      </div>
      <pre className={styles.prompt}>{prompt}</pre>
    </div>
  );
}
