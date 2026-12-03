import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import {
  Empty, Field, Loading, Notice, PageHead, Pager, SubjectSelect, Tabs, Tag, Who, fmt,
  splitList, toIso, useAction, useFetch, useForm, useSubjects,
} from '../ui.jsx';

function CreateClass({ subjects, onCancel }) {
  const nav = useNavigate();
  const [v, bind] = useForm({
    subjectId: '', topic: '', title: '', description: '', prerequisites: '',
    capacity: 30, startsAt: '', durationMinutes: 60, meetingLink: '', resources: '',
  });
  const { run, busy, error } = useAction();

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api('/api/classes', {
        method: 'POST',
        body: {
          subjectId: v.subjectId,
          topic: v.topic.trim() || null,
          title: v.title.trim(),
          description: v.description.trim(),
          prerequisites: v.prerequisites.trim() || null,
          capacity: Number(v.capacity),
          startsAt: toIso(v.startsAt),
          durationMinutes: Number(v.durationMinutes),
          meetingLink: v.meetingLink.trim(),
          resources: splitList(v.resources),
        },
      }),
    );
    if (created) nav(`/classes/${created.session.id}`);
  };

  return (
    <form className="panel form" onSubmit={submit}>
      <h2>Schedule a class</h2>
      <div className="grid2">
        <Field label="Subject">
          <SubjectSelect subjects={subjects} required {...bind('subjectId')} />
        </Field>
        <Field label="Topic (optional)">
          <input maxLength={100} {...bind('topic')} />
        </Field>
      </div>
      <Field label="Title">
        <input required maxLength={200} {...bind('title')} />
      </Field>
      <Field label="What will you cover?">
        <textarea required rows={4} maxLength={5000} {...bind('description')} />
      </Field>
      <Field label="Prerequisites (optional)">
        <input maxLength={1000} {...bind('prerequisites')} />
      </Field>
      <div className="grid2">
        <Field label="Starts at">
          <input type="datetime-local" required {...bind('startsAt')} />
        </Field>
        <Field label="Length in minutes (15 to 480)">
          <input type="number" min={15} max={480} required {...bind('durationMinutes')} />
        </Field>
        <Field label="Seats (1 to 500)">
          <input type="number" min={1} max={500} required {...bind('capacity')} />
        </Field>
        <Field label="Meeting link" hint="Only enrolled students see it. Must start with https://">
          <input type="url" required pattern="https://.*" {...bind('meetingLink')} />
        </Field>
      </div>
      <Field label="Resources (optional)" hint="One web address per line.">
        <textarea rows={2} {...bind('resources')} />
      </Field>
      <Notice error={error} />
      <div className="actions">
        <button className="btn primary" disabled={busy}>{busy ? 'Scheduling…' : 'Schedule class'}</button>
        <button type="button" className="btn ghost" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  );
}

export default function Classes() {
  const subjects = useSubjects();
  const [view, setView] = useState('ALL');
  const [status, setStatus] = useState('SCHEDULED');
  const [subjectId, setSubjectId] = useState('');
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const list = useFetch(
    () => api('/api/classes', { params: { view, status, subjectId, page } }),
    [view, status, subjectId, page],
  );

  const change = (setter) => (value) => {
    setPage(0);
    setter(value);
  };

  return (
    <>
      <PageHead title="Classes" sub="Peer-taught sessions. Teaching a completed class earns points.">
        {!creating && <button className="btn primary" onClick={() => setCreating(true)}>Schedule a class</button>}
      </PageHead>
      {creating && <CreateClass subjects={subjects.data} onCancel={() => setCreating(false)} />}

      <Tabs
        tabs={[['ALL', 'All classes'], ['ENROLLED', 'I am enrolled'], ['TEACHING', 'I teach']]}
        value={view}
        onChange={change(setView)}
      />
      <div className="filters">
        <select aria-label="Status" value={status} onChange={(e) => change(setStatus)(e.target.value)}>
          <option value="SCHEDULED">Upcoming</option>
          <option value="COMPLETED">Completed</option>
          <option value="CANCELLED">Cancelled</option>
          <option value="">Any status</option>
        </select>
        <SubjectSelect
          subjects={subjects.data}
          allowAll
          aria-label="Subject"
          value={subjectId}
          onChange={(e) => change(setSubjectId)(e.target.value)}
        />
      </div>

      <Loading state={list} />
      {list.data?.items.length === 0 && <Empty title="No classes here">Change the filters, or schedule one yourself.</Empty>}
      {list.data?.items.map((c) => (
        <Link to={`/classes/${c.id}`} className="row" key={c.id}>
          <div>
            <strong>{c.title}</strong>
            <small className="muted">
              {fmt(c.startsAt)} · {c.durationMinutes} min · by <Who id={c.instructorId} link={false} />
            </small>
          </div>
          <span className="row-side">
            <Tag tone={c.status === 'SCHEDULED' ? '' : c.status === 'COMPLETED' ? 'ok' : 'bad'}>{c.status.toLowerCase()}</Tag>
            <Tag>{c.enrolledCount}/{c.capacity}</Tag>
          </span>
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}
