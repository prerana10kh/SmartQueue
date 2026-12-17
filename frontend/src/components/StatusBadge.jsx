/**
 * Displays a color-coded pill badge for token status.
 */
export default function StatusBadge({ status }) {
  const cls = `badge badge-${(status || 'waiting').toLowerCase()}`;
  return <span className={cls}>{status}</span>;
}

