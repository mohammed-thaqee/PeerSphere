import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api';
import {
  Empty, Field, Loading, Notice, PageHead, Pager, SubjectSelect, Tag, Who, fmtDay,
  splitList, useAction, useFetch, useForm, useSubjects,
} from '../ui.jsx';

function AskForm({ subjects, onCancel }) {
  const nav = useNavigate();
  const [v, bind] = useForm({ subjectId: '', topic: '', title: '', body: '', links: '' });
  const { run, busy, error } = useAction();

  const submit = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api('/api/questions', {
        method: 'POST',
        body: {
          subjectId: v.subjectId,
          topic: v.topic.trim() || null,
          title: v.title.trim(),
          body: v.body.trim(),
          links: splitList(v.links),
        },
      }),
    );
    if (created) nav(`/questions/${created.question.id}`);
  };

  return (
    <form className="panel form" onSubmit={submit}>
      <h2>Ask a question</h2>
      <div className="grid2">
        <Field label="Subject">
          <SubjectSelect subjects={subjects} required {...bind('subjectId')} />
        </Field>
        <Field label="Topic (optional)">
          <input maxLength={100} placeholder="For example: recursion" {...bind('topic')} />
        </Field>
      </div>
      <Field label="Title">
        <input required maxLength={200} {...bind('title')} />
      </Field>
      <Field label="Details" hint="Paste code straight into this box.">
        <textarea required rows={6} maxLength={10000} {...bind('body')} />
      </Field>
      <Field label="Links (optional)" hint="One web address per line, for screenshots or documents.">
        <textarea rows={2} {...bind('links')} />
      </Field>
      <Notice error={error} />
      <div className="actions">
        <button className="btn primary" disabled={busy}>
          {busy ? 'Posting…' : 'Post question'}
        </button>
        <button type="button" className="btn ghost" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}

export default function Questions() {
  const subjects = useSubjects();
  const [filters, bind] = useForm({ q: '', subjectId: '', solved: '', sort: 'RECENT' });
  const [applied, setApplied] = useState(filters);
  const [page, setPage] = useState(0);
  const [asking, setAsking] = useState(false);
  const list = useFetch(() => api('/api/questions', { params: { ...applied, page } }), [applied, page]);

  const search = (e) => {
    e.preventDefault();
    setPage(0);
    setApplied(filters);
  };

  return (
    <>
      <PageHead title="Questions" sub="Ask for help, or answer someone else. Accepted answers earn points.">
        {!asking && (
          <button className="btn primary" onClick={() => setAsking(true)}>
            Ask a question
          </button>
        )}
      </PageHead>

      {asking && <AskForm subjects={subjects.data} onCancel={() => setAsking(false)} />}

      <form className="filters" onSubmit={search}>
        <input type="search" placeholder="Search questions" aria-label="Search questions" {...bind('q')} />
        <SubjectSelect subjects={subjects.data} allowAll aria-label="Subject" {...bind('subjectId')} />
        <select aria-label="Status" {...bind('solved')}>
          <option value="">Any status</option>
          <option value="false">Unanswered</option>
          <option value="true">Solved</option>
        </select>
        <select aria-label="Sort" {...bind('sort')}>
          <option value="RECENT">Newest</option>
          <option value="ACTIVE">Recently active</option>
          <option value="POPULAR">Most answers</option>
        </select>
        <button className="btn">Search</button>
      </form>

      <Loading state={list} />
      {list.data?.items.length === 0 && (
        <Empty title="No questions found">Try a different search, or ask the first question.</Empty>
      )}
      {list.data?.items.map((q) => (
        <Link to={`/questions/${q.id}`} className="row" key={q.id}>
          <div>
            <strong>{q.title}</strong>
            <small className="muted">
              <Who id={q.authorId} link={false} /> · {fmtDay(q.createdAt)}
              {q.topic ? ` · ${q.topic}` : ''}
            </small>
          </div>
          <span className="row-side">
            {q.solved && <Tag tone="ok">Solved</Tag>}
            <Tag>{q.answerCount} answers</Tag>
          </span>
        </Link>
      ))}
      <Pager data={list.data} onPage={setPage} />
    </>
  );
}
