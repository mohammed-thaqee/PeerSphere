import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Field, Loading, Notice, PageHead, Pager, Tag, Who, fmt, minutesLabel, useAction, useFetch, useForm } from '../ui.jsx';
import { REG_TONES } from './Volunteering.jsx';

function SubmitHours({ id, current, onDone }) {
  const [v, bind] = useForm({ minutes: current?.claimedMinutes ?? 60, note: current?.studentNote ?? '' });
  const { run, busy, error } = useAction();
  const submit = async (e) => {
    e.preventDefault();
    const ok = await run(() =>
      api(`/api/volunteering/opportunities/${id}/registration/submit`, {
        method: 'POST',
        body: { minutes: Number(v.minutes), note: v.note.trim() || null },
      }),
    );
    if (ok) onDone();
  };
  return (
    <form className="panel form" onSubmit={submit}>
      <h2>{current?.status === 'REJECTED' ? 'Correct and submit again' : 'Submit your hours'}</h2>
      {current?.status === 'REJECTED' && current.reviewComment && <p className="muted">Coordinator: {current.reviewComment}</p>}
      <div className="grid2">
        <Field label="Minutes volunteered (15 to 720)">
          <input type="number" min={15} max={720} required {...bind('minutes')} />
        </Field>
      </div>
      <Field label="Note (optional)"><textarea rows={2} maxLength={1000} {...bind('note')} /></Field>
      <Notice error={error} />
      <div className="actions"><button className="btn primary" disabled={busy}>Submit for approval</button></div>
    </form>
  );
}

function Review({ registration, onDone }) {
  const [v, bind] = useForm({ approvedMinutes: '', comment: '' });
  const { run, busy, error } = useAction();
  const approve = () => run(async () => {
    await api(`/api/volunteering/registrations/${registration.id}/approve`, {
      method: 'POST',
      body: {
        approvedMinutes: v.approvedMinutes === '' ? null : Number(v.approvedMinutes),
        comment: v.comment.trim() || null,
      },
    });
    onDone();
  });
  const reject = () => run(async () => {
    await api(`/api/volunteering/registrations/${registration.id}/reject`, {
      method: 'POST',
      body: { comment: v.comment.trim() },
    });
    onDone();
  });
  return (
    <div className="inline-form">
      <div className="grid2">
        <Field label={`Approved minutes (claimed ${registration.claimedMinutes})`} hint="Leave empty to approve the full claim.">
          <input type="number" min={1} max={720} {...bind('approvedMinutes')} />
        </Field>
        <Field label="Comment" hint="Required if you reject.">
          <input maxLength={1000} {...bind('comment')} />
        </Field>
      </div>
      <Notice error={error} />
      <div className="actions">
        <button className="btn primary" disabled={busy} onClick={approve}>Approve</button>
        <button className="btn danger" disabled={busy || !v.comment.trim()} onClick={reject}>Reject</button>
      </div>
    </div>
  );
}

function Registrations({ id }) {
  const [page, setPage] = useState(0);
  const list = useFetch(() => api(`/api/volunteering/opportunities/${id}/registrations`, { params: { page } }), [id, page]);
  return (
    <section>
      <h2>Volunteers</h2>
      <Loading state={list} />
      {list.data?.items.length === 0 && <p className="muted">Nobody has signed up yet.</p>}
      {list.data?.items.map((r) => (
        <div className="row static top" key={r.id}>
          <div className="grow">
            <strong><Who id={r.userId} /></strong>
            {r.claimedMinutes && <small className="muted">Claims {minutesLabel(r.claimedMinutes)}{r.studentNote ? ` · ${r.studentNote}` : ''}</small>}
            {r.status === 'SUBMITTED' && <Review registration={r} onDone={list.reload} />}
          </div>
          <Tag tone={REG_TONES[r.status]}>{r.status.toLowerCase()}</Tag>
        </div>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </section>
  );
}

export default function OpportunityDetail() {
  const { id } = useParams();
  const { user, hasRole } = useAuth();
  const detail = useFetch(() => api(`/api/volunteering/opportunities/${id}`), [id]);
  const { run, busy, error } = useAction();
  const d = detail.data;
  const o = d?.opportunity;
  const mine = d?.myRegistration;
  const open = o?.status === 'OPEN';
  const manager = o && (o.creatorId === user.id || hasRole('ADMIN'));

  const act = (method, path) => () => run(async () => {
    await api(`/api/volunteering/opportunities/${id}${path}`, { method });
    detail.reload();
  });

  return (
    <>
      <p><Link to="/volunteering">← All opportunities</Link></p>
      <Loading state={detail} />
      {d && (
        <>
          <PageHead title={o.title}>
            <Tag tone={open ? '' : 'bad'}>{o.status.toLowerCase()}</Tag>
          </PageHead>
          <p className="muted">
            {fmt(o.startsAt)} · {minutesLabel(o.durationMinutes)}{o.location ? ` · ${o.location}` : ''} · {o.registeredCount} of {o.capacity} places taken
          </p>
          <p className="prose">{d.description}</p>
          <Notice error={error} />

          {mine && (
            <p>
              Your status: <Tag tone={REG_TONES[mine.status]}>{mine.status.toLowerCase()}</Tag>
              {mine.status === 'APPROVED' && <> {minutesLabel(mine.approvedMinutes)} approved.</>}
            </p>
          )}
          <div className="actions">
            {open && !mine && <button className="btn primary" disabled={busy} onClick={act('PUT', '/registration')}>Sign up</button>}
            {open && mine?.status === 'REGISTERED' && <button className="btn" disabled={busy} onClick={act('DELETE', '/registration')}>Withdraw</button>}
            {manager && open && <button className="btn danger" disabled={busy} onClick={act('POST', '/cancel')}>Cancel opportunity</button>}
          </div>

          {mine && (mine.status === 'REGISTERED' || mine.status === 'REJECTED') && (
            <SubmitHours id={id} current={mine} onDone={detail.reload} />
          )}
          {manager && <Registrations id={id} />}
        </>
      )}
    </>
  );
}
