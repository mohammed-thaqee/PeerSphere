import { useState } from 'react';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import {
  EVENT_LABELS, Empty, Field, Loading, Notice, PageHead, Tabs, Tag, fmtDay, useAction, useFetch, useForm, useSubjects,
} from '../ui.jsx';

const ROLES = ['STUDENT', 'ALUMNI', 'COORDINATOR', 'ADMIN'];

function UserRow({ u, onChange }) {
  const { user } = useAuth();
  const [roles, setRoles] = useState(u.roles);
  const { run, busy, error } = useAction();
  const self = u.id === user.id;

  const setStatus = (status) => run(async () => {
    await api(`/api/admin/users/${u.id}/status`, { method: 'PUT', body: { status } });
    onChange();
  });
  const saveRoles = () => run(async () => {
    await api(`/api/admin/users/${u.id}/roles`, { method: 'PUT', body: { roles } });
    onChange();
  });
  const toggle = (r) => setRoles((cur) => (cur.includes(r) ? cur.filter((x) => x !== r) : [...cur, r]));
  const changed = roles.length !== u.roles.length || roles.some((r) => !u.roles.includes(r));

  return (
    <div className="row static top">
      <div className="grow">
        <strong>{u.fullName}</strong>
        <small className="muted">{u.email} · joined {fmtDay(u.createdAt)}</small>
        <div className="checks">
          {ROLES.map((r) => (
            <label className="check inline" key={r}>
              <input type="checkbox" checked={roles.includes(r)} onChange={() => toggle(r)} disabled={self} />
              <span>{r.toLowerCase()}</span>
            </label>
          ))}
          {changed && <button className="btn" disabled={busy || roles.length === 0} onClick={saveRoles}>Save roles</button>}
        </div>
        <Notice error={error} />
      </div>
      <span className="row-side">
        <Tag tone={u.status === 'ACTIVE' ? 'ok' : u.status === 'SUSPENDED' ? 'bad' : 'gold'}>
          {u.status.replace('_', ' ').toLowerCase()}
        </Tag>
        {!self && u.status !== 'ACTIVE' && <button className="btn primary" disabled={busy} onClick={() => setStatus('ACTIVE')}>Activate</button>}
        {!self && u.status === 'ACTIVE' && <button className="btn danger" disabled={busy} onClick={() => setStatus('SUSPENDED')}>Suspend</button>}
      </span>
    </div>
  );
}

function Users() {
  const [status, setStatus] = useState('PENDING_VERIFICATION');
  const [page, setPage] = useState(0);
  const list = useFetch(() => api('/api/admin/users', { params: { status, page } }), [status, page]);
  return (
    <>
      <div className="filters">
        <select aria-label="Status" value={status} onChange={(e) => { setPage(0); setStatus(e.target.value); }}>
          <option value="PENDING_VERIFICATION">Waiting for approval</option>
          <option value="ACTIVE">Active</option>
          <option value="SUSPENDED">Suspended</option>
        </select>
      </div>
      <Loading state={list} />
      {list.data?.length === 0 && <Empty title="Nobody here">No accounts have this status.</Empty>}
      {list.data?.map((u) => <UserRow key={`${u.id}-${u.status}`} u={u} onChange={list.reload} />)}
      {list.data && (
        <nav className="pager">
          <button className="btn ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <button className="btn ghost" disabled={list.data.length < 20} onClick={() => setPage(page + 1)}>Next</button>
        </nav>
      )}
    </>
  );
}

function RuleRow({ rule, onSaved }) {
  const [points, setPoints] = useState(rule.points);
  const [max, setMax] = useState(rule.maxPerDay ?? '');
  const { run, busy, error } = useAction();
  const save = () => run(async () => {
    await api(`/api/admin/point-rules/${rule.eventType}`, {
      method: 'PUT',
      body: { points: Number(points), maxPerDay: max === '' ? null : Number(max) },
    });
    onSaved();
  });
  const hourly = rule.eventType === 'VolunteeringApproved';
  return (
    <div className="row static top">
      <div className="grow">
        <strong>{EVENT_LABELS[rule.eventType] || rule.eventType}</strong>
        <small className="muted">{hourly ? 'Points are per approved hour' : 'Points per event'}</small>
        <Notice error={error} />
      </div>
      <span className="row-side">
        <label className="mini"><span>Points</span><input type="number" min={0} max={1000} value={points} onChange={(e) => setPoints(e.target.value)} /></label>
        <label className="mini"><span>Daily limit</span><input type="number" min={1} max={1000} placeholder="none" value={max} onChange={(e) => setMax(e.target.value)} /></label>
        <button className="btn" disabled={busy} onClick={save}>Save</button>
      </span>
    </div>
  );
}

function Rules() {
  const { hasRole } = useAuth();
  const rules = useFetch(() => api('/api/admin/point-rules'), []);
  if (!hasRole('ADMIN')) return <p className="muted">Only administrators can change point rules.</p>;
  return (
    <>
      <p className="muted">Changes apply to events processed from now on. Points already awarded stay as they are.</p>
      <Loading state={rules} />
      {rules.data?.map((r) => <RuleRow key={r.eventType} rule={r} onSaved={rules.reload} />)}
    </>
  );
}

function Subjects() {
  const subjects = useSubjects();
  const [v, bind, setV] = useForm({ name: '' });
  const { run, busy, error } = useAction();
  const add = async (e) => {
    e.preventDefault();
    const created = await run(() => api('/api/subjects', { method: 'POST', body: { name: v.name.trim() } }));
    if (created) {
      setV({ name: '' });
      subjects.reload();
    }
  };
  return (
    <>
      <form className="panel form" onSubmit={add}>
        <Field label="New subject"><input required maxLength={100} {...bind('name')} /></Field>
        <Notice error={error} />
        <div className="actions"><button className="btn primary" disabled={busy}>Add subject</button></div>
      </form>
      <div className="tags">{subjects.data?.map((s) => <Tag key={s.id}>{s.name}</Tag>)}</div>
    </>
  );
}

export default function Admin() {
  const { hasRole } = useAuth();
  const tabs = [];
  if (hasRole('ADMIN')) tabs.push(['users', 'Accounts'], ['rules', 'Point rules']);
  tabs.push(['subjects', 'Subjects']);
  const [tab, setTab] = useState(tabs[0][0]);
  return (
    <>
      <PageHead title="Administration" sub="Approve accounts, set point rules and manage subjects." />
      <Tabs tabs={tabs} value={tab} onChange={setTab} />
      {tab === 'users' && <Users />}
      {tab === 'rules' && <Rules />}
      {tab === 'subjects' && <Subjects />}
    </>
  );
}
