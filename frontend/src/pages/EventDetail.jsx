import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Loading, Notice, PageHead, Tag, Who, fmt, useAction, useFetch } from '../ui.jsx';

export default function EventDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const detail = useFetch(() => api(`/api/events/${id}`), [id]);
  const { run, busy, error } = useAction();
  const d = detail.data;
  const e = d?.event;
  const organizing = e && e.organizerId === user.id;
  const open = e?.status === 'SCHEDULED';

  const act = (method, path) => () => run(async () => {
    await api(`/api/events/${id}${path}`, { method });
    detail.reload();
  });

  return (
    <>
      <Loading state={detail} />
      {d && (
        <>
          <p><Link to={`/communities/${e.communityId}`}>← Back to the community</Link></p>
          <PageHead title={e.title}>
            <Tag tone={e.status === 'SCHEDULED' ? '' : e.status === 'COMPLETED' ? 'ok' : 'bad'}>{e.status.toLowerCase()}</Tag>
          </PageHead>
          <p className="muted">
            Organised by <Who id={e.organizerId} /> · {fmt(e.startsAt)} · {e.durationMinutes} minutes
            {d.location ? ` · ${d.location}` : ''} · {e.rsvpCount} going
          </p>
          <p className="prose">{d.description}</p>
          <Notice error={error} />
          <div className="actions">
            {open && !d.attending && <button className="btn primary" disabled={busy} onClick={act('PUT', '/rsvp')}>I am going</button>}
            {open && d.attending && <button className="btn" disabled={busy} onClick={act('DELETE', '/rsvp')}>Cancel my RSVP</button>}
            {organizing && open && (
              <>
                <button className="btn primary" disabled={busy} onClick={act('POST', '/complete')}>Mark as completed</button>
                <button className="btn danger" disabled={busy} onClick={act('POST', '/cancel')}>Cancel event</button>
              </>
            )}
          </div>
        </>
      )}
    </>
  );
}
