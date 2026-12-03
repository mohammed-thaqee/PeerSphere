import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Loading, Notice, PageHead, Tag, Who, fmt, useAction, useFetch } from '../ui.jsx';

export default function ClassDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const detail = useFetch(() => api(`/api/classes/${id}`), [id]);
  const roster = useFetch(
    () => (detail.data?.session.instructorId === user.id ? api(`/api/classes/${id}/enrollments`) : Promise.resolve(null)),
    [id, detail.data?.session.instructorId, detail.data?.session.enrolledCount],
  );
  const { run, busy, error } = useAction();

  const d = detail.data;
  const c = d?.session;
  const teaching = c && c.instructorId === user.id;
  const open = c?.status === 'SCHEDULED';

  const act = (method, path) => () =>
    run(async () => {
      await api(`/api/classes/${id}${path}`, { method });
      detail.reload();
    });

  return (
    <>
      <p><Link to="/classes">← All classes</Link></p>
      <Loading state={detail} />
      {d && (
        <>
          <PageHead title={c.title}>
            <Tag tone={c.status === 'SCHEDULED' ? '' : c.status === 'COMPLETED' ? 'ok' : 'bad'}>{c.status.toLowerCase()}</Tag>
          </PageHead>
          <p className="muted">
            Taught by <Who id={c.instructorId} /> · {fmt(c.startsAt)} · {c.durationMinutes} minutes · {c.enrolledCount} of {c.capacity} seats taken
            {c.topic ? ` · ${c.topic}` : ''}
          </p>
          <p className="prose">{d.description}</p>
          {d.prerequisites && <p><strong>Before you come:</strong> {d.prerequisites}</p>}
          {d.resources?.length > 0 && (
            <ul className="links">
              {d.resources.map((r) => <li key={r}><a href={r} target="_blank" rel="noreferrer noopener">{r}</a></li>)}
            </ul>
          )}
          {d.meetingLink && (
            <p>
              <a className="btn primary" href={d.meetingLink} target="_blank" rel="noreferrer noopener">Join the meeting</a>
            </p>
          )}

          <Notice error={error} />
          <div className="actions">
            {!teaching && open && !d.enrolled && (
              <button className="btn primary" disabled={busy} onClick={act('PUT', '/enrollment')}>Enrol</button>
            )}
            {!teaching && open && d.enrolled && (
              <button className="btn" disabled={busy} onClick={act('DELETE', '/enrollment')}>Withdraw</button>
            )}
            {teaching && open && (
              <>
                <button className="btn primary" disabled={busy} onClick={act('POST', '/complete')}>Mark as completed</button>
                <button className="btn danger" disabled={busy} onClick={act('POST', '/cancel')}>Cancel class</button>
              </>
            )}
          </div>

          {teaching && (
            <section>
              <h2>Enrolled students</h2>
              {roster.data?.length === 0 && <p className="muted">Nobody has enrolled yet.</p>}
              {roster.data?.map((r) => (
                <div className="row static" key={r.userId}>
                  <Who id={r.userId} />
                  <small className="muted">Enrolled {fmt(r.enrolledAt)}</small>
                </div>
              ))}
            </section>
          )}
        </>
      )}
    </>
  );
}
