import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import {
  Empty, Field, Loading, Notice, PageHead, Pager, Tabs, Tag, Who, fmt, fmtDay, toIso,
  useAction, useFetch, useForm,
} from '../ui.jsx';

function Posts({ id, role }) {
  const [page, setPage] = useState(0);
  const [writing, setWriting] = useState(false);
  const nav = useNavigate();
  const list = useFetch(() => api(`/api/communities/${id}/posts`, { params: { page } }), [id, page]);
  const [v, bind] = useForm({ type: 'DISCUSSION', title: '', body: '' });
  const { run, busy, error } = useAction();
  const canAnnounce = role === 'OWNER' || role === 'MODERATOR';

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api(`/api/communities/${id}/posts`, {
        method: 'POST',
        body: { type: v.type, title: v.title.trim(), body: v.body.trim() },
      }),
    );
    if (created) nav(`/posts/${created.post.id}`);
  };

  return (
    <>
      {role && !writing && (
        <p><button className="btn primary" onClick={() => setWriting(true)}>New post</button></p>
      )}
      {writing && (
        <form className="panel form" onSubmit={submit}>
          {canAnnounce && (
            <Field label="Type">
              <select {...bind('type')}>
                <option value="DISCUSSION">Discussion</option>
                <option value="ANNOUNCEMENT">Announcement</option>
              </select>
            </Field>
          )}
          <Field label="Title"><input required maxLength={200} {...bind('title')} /></Field>
          <Field label="Message"><textarea required rows={5} maxLength={10000} {...bind('body')} /></Field>
          <Notice error={error} />
          <div className="actions">
            <button className="btn primary" disabled={busy}>{busy ? 'Posting…' : 'Post'}</button>
            <button type="button" className="btn ghost" onClick={() => setWriting(false)}>Cancel</button>
          </div>
        </form>
      )}
      <Loading state={list} />
      {list.data?.items.length === 0 && <Empty title="No posts yet">Start the conversation.</Empty>}
      {list.data?.items.map((p) => (
        <Link to={`/posts/${p.id}`} className="row" key={p.id}>
          <div>
            <strong>{p.title}</strong>
            <small className="muted"><Who id={p.authorId} link={false} /> · {fmtDay(p.createdAt)}</small>
          </div>
          <span className="row-side">
            {p.type === 'ANNOUNCEMENT' && <Tag tone="gold">Announcement</Tag>}
            <Tag>{p.commentCount} comments</Tag>
          </span>
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}

function Events({ id, role }) {
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const nav = useNavigate();
  const list = useFetch(() => api(`/api/communities/${id}/events`, { params: { page } }), [id, page]);
  const [v, bind] = useForm({ title: '', description: '', location: '', startsAt: '', durationMinutes: 60 });
  const { run, busy, error } = useAction();

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api(`/api/communities/${id}/events`, {
        method: 'POST',
        body: {
          title: v.title.trim(),
          description: v.description.trim(),
          location: v.location.trim() || null,
          startsAt: toIso(v.startsAt),
          durationMinutes: Number(v.durationMinutes),
        },
      }),
    );
    if (created) nav(`/events/${created.event.id}`);
  };

  return (
    <>
      {role && !creating && (
        <p><button className="btn primary" onClick={() => setCreating(true)}>Plan an event</button></p>
      )}
      {creating && (
        <form className="panel form" onSubmit={submit}>
          <Field label="Title"><input required maxLength={200} {...bind('title')} /></Field>
          <Field label="Description"><textarea required rows={3} maxLength={5000} {...bind('description')} /></Field>
          <div className="grid2">
            <Field label="Location (optional)"><input maxLength={300} {...bind('location')} /></Field>
            <Field label="Starts at"><input type="datetime-local" required {...bind('startsAt')} /></Field>
            <Field label="Length in minutes (15 to 1440)">
              <input type="number" min={15} max={1440} required {...bind('durationMinutes')} />
            </Field>
          </div>
          <Notice error={error} />
          <div className="actions">
            <button className="btn primary" disabled={busy}>{busy ? 'Saving…' : 'Create event'}</button>
            <button type="button" className="btn ghost" onClick={() => setCreating(false)}>Cancel</button>
          </div>
        </form>
      )}
      <Loading state={list} />
      {list.data?.items.length === 0 && <Empty title="No events yet">Plan one for the community.</Empty>}
      {list.data?.items.map((e) => (
        <Link to={`/events/${e.id}`} className="row" key={e.id}>
          <div>
            <strong>{e.title}</strong>
            <small className="muted">{fmt(e.startsAt)} · {e.durationMinutes} min</small>
          </div>
          <span className="row-side">
            <Tag tone={e.status === 'SCHEDULED' ? '' : e.status === 'COMPLETED' ? 'ok' : 'bad'}>{e.status.toLowerCase()}</Tag>
            <Tag>{e.rsvpCount} going</Tag>
          </span>
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}

function Members({ id, role, reloadCommunity }) {
  const { user } = useAuth();
  const [page, setPage] = useState(0);
  const list = useFetch(() => api(`/api/communities/${id}/members`, { params: { page } }), [id, page]);
  const { run, busy, error } = useAction();
  const isOwner = role === 'OWNER';

  const setRole = (userId, next) => run(async () => {
    await api(`/api/communities/${id}/members/${userId}/role`, { method: 'PUT', body: { role: next } });
    list.reload();
  });
  const remove = (userId) => run(async () => {
    await api(`/api/communities/${id}/members/${userId}`, { method: 'DELETE' });
    list.reload();
    reloadCommunity();
  });

  return (
    <>
      <Notice error={error} />
      <Loading state={list} />
      {list.data?.items.map((m) => (
        <div className="row static" key={m.userId}>
          <div>
            <Who id={m.userId} />
            <small className="muted">Joined {fmtDay(m.joinedAt)}</small>
          </div>
          <span className="row-side">
            <Tag tone={m.role === 'MEMBER' ? '' : 'gold'}>{m.role.toLowerCase()}</Tag>
            {isOwner && m.role !== 'OWNER' && m.userId !== user.id && (
              <>
                <button className="btn ghost" disabled={busy} onClick={() => setRole(m.userId, m.role === 'MODERATOR' ? 'MEMBER' : 'MODERATOR')}>
                  {m.role === 'MODERATOR' ? 'Make member' : 'Make moderator'}
                </button>
                <button className="btn danger" disabled={busy} onClick={() => remove(m.userId)}>Remove</button>
              </>
            )}
          </span>
        </div>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}

export default function CommunityDetail() {
  const { id } = useParams();
  const [tab, setTab] = useState('posts');
  const detail = useFetch(() => api(`/api/communities/${id}`), [id]);
  const { run, busy, error } = useAction();
  const d = detail.data;
  const role = d?.myRole;

  const join = () => run(async () => {
    await api(`/api/communities/${id}/membership`, { method: 'PUT' });
    detail.reload();
  });
  const leave = () => run(async () => {
    await api(`/api/communities/${id}/membership`, { method: 'DELETE' });
    detail.reload();
  });

  return (
    <>
      <p><Link to="/communities">← All communities</Link></p>
      <Loading state={detail} />
      {d && (
        <>
          <PageHead title={d.community.name} sub={`${d.community.memberCount} members${d.community.category ? ` · ${d.community.category}` : ''}`}>
            {!role && <button className="btn primary" disabled={busy} onClick={join}>Join</button>}
            {role && role !== 'OWNER' && <button className="btn" disabled={busy} onClick={leave}>Leave</button>}
          </PageHead>
          <p className="prose">{d.description}</p>
          <Notice error={error} />
          {!role && <p className="muted">Join this community to post, plan events and RSVP.</p>}
          <Tabs tabs={[['posts', 'Posts'], ['events', 'Events'], ['members', 'Members']]} value={tab} onChange={setTab} />
          {tab === 'posts' && <Posts id={id} role={role} />}
          {tab === 'events' && <Events id={id} role={role} />}
          {tab === 'members' && <Members id={id} role={role} reloadCommunity={detail.reload} />}
        </>
      )}
    </>
  );
}
