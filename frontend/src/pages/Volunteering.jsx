import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import {
  Empty, Field, Loading, Notice, PageHead, Pager, Tabs, Tag, fmt, minutesLabel, toIso,
  useAction, useFetch, useForm,
} from '../ui.jsx';

const REG_TONES = { REGISTERED: '', SUBMITTED: 'gold', APPROVED: 'ok', REJECTED: 'bad' };
export { REG_TONES };

function CreateOpportunity({ onCancel }) {
  const nav = useNavigate();
  const [v, bind] = useForm({ title: '', description: '', location: '', startsAt: '', durationMinutes: 120, capacity: 20 });
  const { run, busy, error } = useAction();

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api('/api/volunteering/opportunities', {
        method: 'POST',
        body: {
          title: v.title.trim(),
          description: v.description.trim(),
          location: v.location.trim() || null,
          startsAt: toIso(v.startsAt),
          durationMinutes: Number(v.durationMinutes),
          capacity: Number(v.capacity),
        },
      }),
    );
    if (created) nav(`/volunteering/${created.opportunity.id}`);
  };

  return (
    <form className="panel form" onSubmit={submit}>
      <h2>Post a volunteering opportunity</h2>
      <Field label="Title"><input required maxLength={200} {...bind('title')} /></Field>
      <Field label="Description"><textarea required rows={3} maxLength={5000} {...bind('description')} /></Field>
      <div className="grid2">
        <Field label="Location (optional)"><input maxLength={300} {...bind('location')} /></Field>
        <Field label="Starts at"><input type="datetime-local" required {...bind('startsAt')} /></Field>
        <Field label="Length in minutes (30 to 720)">
          <input type="number" min={30} max={720} required {...bind('durationMinutes')} />
        </Field>
        <Field label="Volunteers needed (1 to 500)">
          <input type="number" min={1} max={500} required {...bind('capacity')} />
        </Field>
      </div>
      <Notice error={error} />
      <div className="actions">
        <button className="btn primary" disabled={busy}>{busy ? 'Posting…' : 'Post opportunity'}</button>
        <button type="button" className="btn ghost" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  );
}

function Opportunities() {
  const [status, setStatus] = useState('OPEN');
  const [page, setPage] = useState(0);
  const list = useFetch(() => api('/api/volunteering/opportunities', { params: { status, page } }), [status, page]);
  return (
    <>
      <div className="filters">
        <select aria-label="Status" value={status} onChange={(e) => { setPage(0); setStatus(e.target.value); }}>
          <option value="OPEN">Open</option>
          <option value="CANCELLED">Cancelled</option>
          <option value="">Any status</option>
        </select>
      </div>
      <Loading state={list} />
      {list.data?.items.length === 0 && <Empty title="No opportunities">Coordinators post them here.</Empty>}
      {list.data?.items.map((o) => (
        <Link to={`/volunteering/${o.id}`} className="row" key={o.id}>
          <div>
            <strong>{o.title}</strong>
            <small className="muted">{fmt(o.startsAt)}{o.location ? ` · ${o.location}` : ''} · {minutesLabel(o.durationMinutes)}</small>
          </div>
          <span className="row-side">
            <Tag tone={o.status === 'OPEN' ? '' : 'bad'}>{o.status.toLowerCase()}</Tag>
            <Tag>{o.registeredCount}/{o.capacity}</Tag>
          </span>
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}

function Mine() {
  const [page, setPage] = useState(0);
  const list = useFetch(() => api('/api/volunteering/registrations/mine', { params: { page } }), [page]);
  return (
    <>
      <Loading state={list} />
      {list.data?.items.length === 0 && <Empty title="You have not signed up for anything">Pick an opportunity first.</Empty>}
      {list.data?.items.map((r) => (
        <Link to={`/volunteering/${r.opportunityId}`} className="row" key={r.id}>
          <div>
            <strong>
              {r.status === 'APPROVED'
                ? `${minutesLabel(r.approvedMinutes)} approved`
                : r.claimedMinutes
                  ? `${minutesLabel(r.claimedMinutes)} claimed`
                  : 'Signed up'}
            </strong>
            {r.reviewComment && <small className="muted">Coordinator: {r.reviewComment}</small>}
          </div>
          <Tag tone={REG_TONES[r.status]}>{r.status.toLowerCase()}</Tag>
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}

export default function Volunteering() {
  const { hasRole } = useAuth();
  const [tab, setTab] = useState('opportunities');
  const [creating, setCreating] = useState(false);
  const canCreate = hasRole('COORDINATOR', 'ADMIN');
  return (
    <>
      <PageHead title="Volunteering" sub="Give your time, log your hours, and get them approved for points (5 per hour by default).">
        {canCreate && !creating && <button className="btn primary" onClick={() => setCreating(true)}>Post an opportunity</button>}
      </PageHead>
      {creating && <CreateOpportunity onCancel={() => setCreating(false)} />}
      <Tabs tabs={[['opportunities', 'Opportunities'], ['mine', 'My sign-ups']]} value={tab} onChange={setTab} />
      {tab === 'opportunities' ? <Opportunities /> : <Mine />}
    </>
  );
}
