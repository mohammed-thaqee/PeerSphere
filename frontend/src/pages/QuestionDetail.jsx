import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Empty, Field, Loading, Notice, PageHead, Tag, Who, fmt, useAction, useFetch, useForm } from '../ui.jsx';

function Answer({ answer, canAccept, onChange }) {
  const { run, busy, error } = useAction();

  const accept = () => run(async () => {
    await api(`/api/answers/${answer.id}/accept`, { method: 'POST' });
    onChange();
  });
  const vote = () => run(async () => {
    await api(`/api/answers/${answer.id}/vote`, { method: answer.votedByMe ? 'DELETE' : 'PUT' });
    onChange();
  });

  return (
    <article className={`answer ${answer.accepted ? 'accepted' : ''}`}>
      <div className="answer-body">
        <p className="prose">{answer.body}</p>
        <small className="muted">
          <Who id={answer.authorId} /> · {fmt(answer.createdAt)}
        </small>
        <Notice error={error} />
      </div>
      <div className="answer-side">
        {answer.accepted && <Tag tone="ok">Accepted</Tag>}
        <button className={`btn ${answer.votedByMe ? 'primary' : ''}`} onClick={vote} disabled={busy} aria-pressed={answer.votedByMe}>
          {answer.votedByMe ? 'Voted' : 'Upvote'} · {answer.voteCount}
        </button>
        {canAccept && !answer.accepted && (
          <button className="btn ghost" onClick={accept} disabled={busy}>
            Accept answer
          </button>
        )}
      </div>
    </article>
  );
}

export default function QuestionDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const detail = useFetch(() => api(`/api/questions/${id}`), [id]);
  const [v, bind, setV] = useForm({ body: '' });
  const { run, busy, error } = useAction();

  const d = detail.data;
  const q = d?.question;
  const isAuthor = q && q.authorId === user.id;

  const post = async (e) => {
    e.preventDefault();
    const created = await run(() =>
      api(`/api/questions/${id}/answers`, { method: 'POST', body: { body: v.body.trim() } }),
    );
    if (created) {
      setV({ body: '' });
      detail.reload();
    }
  };

  return (
    <>
      <p><Link to="/questions">← All questions</Link></p>
      <Loading state={detail} />
      {d && (
        <>
          <PageHead title={q.title}>{q.solved && <Tag tone="ok">Solved</Tag>}</PageHead>
          <p className="muted">
            Asked by <Who id={q.authorId} /> on {fmt(q.createdAt)}
            {q.topic ? ` · ${q.topic}` : ''}
          </p>
          <p className="prose">{d.body}</p>
          {d.links?.length > 0 && (
            <ul className="links">
              {d.links.map((l) => (
                <li key={l}><a href={l} target="_blank" rel="noreferrer noopener">{l}</a></li>
              ))}
            </ul>
          )}

          <h2>{d.answers.length} {d.answers.length === 1 ? 'answer' : 'answers'}</h2>
          {d.answers.length === 0 && <Empty title="No answers yet">Be the first to help.</Empty>}
          {d.answers.map((a) => (
            <Answer key={a.id} answer={a} canAccept={isAuthor && !q.solved} onChange={detail.reload} />
          ))}

          {!isAuthor && (
            <form className="panel form" onSubmit={post}>
              <h2>Your answer</h2>
              <Field label="Answer">
                <textarea required rows={5} maxLength={10000} {...bind('body')} />
              </Field>
              <Notice error={error} />
              <div className="actions">
                <button className="btn primary" disabled={busy}>
                  {busy ? 'Posting…' : 'Post answer'}
                </button>
              </div>
            </form>
          )}
        </>
      )}
    </>
  );
}
