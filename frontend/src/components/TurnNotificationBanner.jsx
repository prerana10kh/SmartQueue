/**
 * Shows live turn notifications (approaching turn, currently serving, or missed turn alert).
 */
export default function TurnNotificationBanner({ token }) {
  if (!token || !token.notificationMessage) return null;

  const level = token.notificationLevel || 'INFO';
  const icons = {
    SUCCESS: '🔔 Now Serving:',
    WARNING: '⏳ Turn Approaching:',
    DANGER: '⚠️ Missed Turn:',
    INFO: 'ℹ️ Queue Update:',
  };

  return (
    <div className={`alert alert-${level}`}>
      <strong>{icons[level] || 'ℹ️'}</strong> {token.notificationMessage}
    </div>
  );
}

