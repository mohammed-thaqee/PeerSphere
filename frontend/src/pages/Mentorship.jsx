import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api';
import {
  Avatar, Empty, Field, Loading, Notice, PageHead, Pager, Tabs, Tag, Who, fmt, useAction, useFetch, useForm,
} from '../ui.jsx';

const TONES = { PENDING: '', ACCEPTED: 'gold', COMPLETED: 'ok', DECLINED: 'bad', CANCELLED: 'bad' };

function RequestForm({ mentor, onDone, onCancel }) {
  const [v, bind] = useForm({ message: '' });
  const { run, busy, error } = useAction();

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api('/api/mentorship/requests', { method: 'POST', body: { mentorId: mentor.id, message: v.message.trim() } }),
    );
    if (created) onDone();
  };

  return (
    <form className="inline-form" onSubmit={submit}>
      <Field label={`Message to ${mentor.fullName}`} hint="Say what you want to learn and what you have tried.">
        <textarea required rows={3} maxLength={1000} {...bind('message')} />
      </Field>
      <Notice error={error} />
      <div className="actions">
        <button className="btn primary" disabled={busy}>{busy ? 'Sending…' : 'Send request'}</button>
        <button type="button" className="btn ghost" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  );
}

function FindMentor({ onSent }) {
  const [params] = useSearchParams();
  const wanted = params.get('mentor');
  const [f, bind] = useForm({ q: '', department: '', skill: '' });
  const [applied, setApplied] = useState(f);
  const [page, setPage] = useState(0);
  const [open, setOpen] = useState(wanted);
  const [sent, setSent] = useState(false);
  const list = useFetch(() => api('/api/users/mentors', { params: { ...applied, page } }), [applied, page]);
  const single = useFetch(() => (wanted ? api(`/api/users/${wanted}`) : Promise.resolve(null)), [wanted]);

  const search = (e) => {
    e.preventDefault();
    setPage(0);
    setApplied(f);
  };

  const items = [...(single.data && single.data.willingToMentor ? [single.data] : []), ...(list.data || []).filter((m) => m.id !== wanted)];

  return (
    <>
      <form className="filters" onSubmit={search}>
        <input type="search" placeholder="Search by name, organisation or domain" aria-label="Search mentors" {...bind('q')} />
        <input placeholder="Department" aria-label="Department" {...bind('department')} />
        <input placeholder="Skill (exact match)" aria-label="Skill" {...bind('skill')} />
        <button className="btn">Search</button>
      </form>
      {sent && <p className="ok-note">Request sent. You can follow it under "Sent by me".</p>}
      <Loading state={list} />
      {list.data?.length === 0 && !single.data && (
        <Empty title="No mentors match">Remove a filter. Members appear here once they tick "willing to mentor" in their profile.</Empty>
      )}
      {items.map((m) => (
        <div className="row static top" key={m.id}>
          <Avatar name={m.fullName} size={40} />
          <div className="grow">
            <strong><Who id={m.id} /></strong>
            <small className="muted">
              {[m.department, m.currentOrganization, m.professionalDomain].filter(Boolean).join(' · ')}
            </small>
            {m.bio && <p>{m.bio}</p>}
            <div className="tags">{m.skills.map((s) => <Tag key={s}>{s}</Tag>)}</div>
            {open === m.id ? (
              <RequestForm
                mentor={m}
                onCancel={() => setOpen(null)}
                onDone={() => { setOpen(null); setSent(true); onSent(); }}
              />
            ) : (
              <button className="btn" onClick={() => { setSent(false); setOpen(m.id); }}>Ask for mentorship</button>
            )}
          </div>
        </div>
      ))}
      {list.data && (
        <nav className="pager">
          <button className="btn ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <button className="btn ghost" disabled={list.data.length < 20} onClick={() => setPage(page + 1)}>Next</button>
        </nav>
      )}
    </>
  );
}

function Requests({ view }) {
  const [page, setPage] = useState(0);
  const list = useFetch(() => api('/api/mentorship/requests', { params: { view, page } }), [view, page]);
  const { run, busy, error } = useAction();
  const incoming = view === 'INCOMING';

  const act = (id, action) => run(async () => {
    await api(`/api/mentorship/requests/${id}/${action}`, { method: 'POST' });
    list.reload();
  });

  return (
    <>
      <Notice error={error} />
      <Loading state={list} />
      {list.data?.items.length === 0 && (
        <Empty title={incoming ? 'No requests for you' : 'You have not asked anyone yet'}>
          {incoming ? 'Requests from mentees appear here.' : 'Use "Find a mentor" to send one.'}
        </Empty>
      )}
      {list.data?.items.map((r) => (
        <div className="row static top" key={r.id}>
          <div className="grow">
            <strong>{incoming ? <>From <Who id={r.menteeId} /></> : <>To <Who id={r.mentorId} /></>}</strong>
            <small className="muted">{fmt(r.createdAt)}</small>
            <p className="prose">{r.message}</p>
            <div className="actions">
              {incoming && r.status === 'PENDING' && (
                <>
                  <button className="btn primary" disabled={busy} onClick={() => act(r.id, 'accept')}>Accept</button>
                  <button className="btn" disabled={busy} onClick={() => act(r.id, 'decline')}>Decline</button>
                </>
              )}
              {!incoming && r.status === 'PENDING' && (
                <button className="btn" disabled={busy} onClick={() => act(r.id, 'cancel')}>Cancel request</button>
              )}
              {!incoming && r.status === 'ACCEPTED' && (
                <button className="btn primary" disabled={busy} onClick={() => act(r.id, 'complete')}>Mark mentorship as completed</button>
              )}
              {incoming && r.status === 'ACCEPTED' && (
                <small className="muted">Your mentee confirms when the mentorship is finished. You earn points then.</small>
              )}
            </div>
          </div>
          <Tag tone={TONES[r.status]}>{r.status.toLowerCase()}</Tag>
        </div>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}

export default function Mentorship() {
  const [params] = useSearchParams();
  const [tab, setTab] = useState(params.get('mentor') ? 'find' : 'find');
  const [refresh, setRefresh] = useState(0);
  return (
    <>
      <PageHead title="Mentorship" sub="Find a mentor, or help someone who asked you." />
      <Tabs
        tabs={[['find', 'Find a mentor'], ['INCOMING', 'Asked of me'], ['OUTGOING', 'Sent by me']]}
        value={tab}
        onChange={setTab}
      />
      {tab === 'find' && <FindMentor onSent={() => setRefresh((n) => n + 1)} />}
      {tab !== 'find' && <Requests key={`${tab}-${refresh}`} view={tab} />}
    </>
  );
}
