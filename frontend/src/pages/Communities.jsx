import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { Empty, Field, Loading, Notice, PageHead, Pager, Tag, useAction, useFetch, useForm } from '../ui.jsx';

function CreateCommunity({ onCancel }) {
  const nav = useNavigate();
  const [v, bind] = useForm({ name: '', description: '', category: '' });
  const { run, busy, error } = useAction();

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api('/api/communities', {
        method: 'POST',
        body: { name: v.name.trim(), description: v.description.trim(), category: v.category.trim() || null },
      }),
    );
    if (created) nav(`/communities/${created.community.id}`);
  };

  return (
    <form className="panel form" onSubmit={submit}>
      <h2>Start a community</h2>
      <div className="grid2">
        <Field label="Name">
          <input required maxLength={100} {...bind('name')} />
        </Field>
        <Field label="Category (optional)" hint="For example: Coding, Robotics, Placements">
          <input maxLength={50} {...bind('category')} />
        </Field>
      </div>
      <Field label="What is it for?">
        <textarea required rows={3} maxLength={2000} {...bind('description')} />
      </Field>
      <Notice error={error} />
      <div className="actions">
        <button className="btn primary" disabled={busy}>{busy ? 'Creating…' : 'Create community'}</button>
        <button type="button" className="btn ghost" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  );
}

export default function Communities() {
  const [f, bind] = useForm({ q: '', category: '' });
  const [applied, setApplied] = useState(f);
  const [mine, setMine] = useState(false);
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const list = useFetch(() => api('/api/communities', { params: { ...applied, mine, page } }), [applied, mine, page]);

  const search = (e) => {
    e.preventDefault();
    setPage(0);
    setApplied(f);
  };

  return (
    <>
      <PageHead title="Communities" sub="Groups for clubs, interests and study circles.">
        {!creating && <button className="btn primary" onClick={() => setCreating(true)}>Start a community</button>}
      </PageHead>
      {creating && <CreateCommunity onCancel={() => setCreating(false)} />}

      <form className="filters" onSubmit={search}>
        <input type="search" placeholder="Search communities" aria-label="Search communities" {...bind('q')} />
        <input placeholder="Category" aria-label="Category" {...bind('category')} />
        <label className="check inline">
          <input type="checkbox" checked={mine} onChange={(e) => { setPage(0); setMine(e.target.checked); }} />
          <span>Only mine</span>
        </label>
        <button className="btn">Search</button>
      </form>

      <Loading state={list} />
      {list.data?.items.length === 0 && <Empty title="No communities found">Start the first one.</Empty>}
      {list.data?.items.map((c) => (
        <Link to={`/communities/${c.id}`} className="row" key={c.id}>
          <div>
            <strong>{c.name}</strong>
            <small className="muted">{c.memberCount} {c.memberCount === 1 ? 'member' : 'members'}</small>
          </div>
          {c.category && <Tag>{c.category}</Tag>}
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}
