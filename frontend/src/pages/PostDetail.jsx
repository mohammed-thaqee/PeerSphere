import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Field, Loading, Notice, PageHead, Tag, Who, fmt, useAction, useFetch, useForm } from '../ui.jsx';

export default function PostDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const nav = useNavigate();
  const detail = useFetch(() => api(`/api/posts/${id}`), [id]);
  const [v, bind, setV] = useForm({ body: '' });
  const { run, busy, error } = useAction();
  const d = detail.data;

  const comment = async (e) => {
    e.preventDefault();
    const created = await run(() => api(`/api/posts/${id}/comments`, { method: 'POST', body: { body: v.body.trim() } }));
    if (created) {
      setV({ body: '' });
      detail.reload();
    }
  };
  const removeComment = (commentId) => run(async () => {
    await api(`/api/comments/${commentId}`, { method: 'DELETE' });
    detail.reload();
  });
  const removePost = () => run(async () => {
    await api(`/api/posts/${id}`, { method: 'DELETE' });
    nav(`/communities/${d.post.communityId}`);
  });

  return (
    <>
      <Loading state={detail} />
      {d && (
        <>
          <p><Link to={`/communities/${d.post.communityId}`}>← Back to the community</Link></p>
          <PageHead title={d.post.title}>
            {d.post.type === 'ANNOUNCEMENT' && <Tag tone="gold">Announcement</Tag>}
            {d.post.authorId === user.id && (
              <button className="btn danger" disabled={busy} onClick={removePost}>Delete post</button>
            )}
          </PageHead>
          <p className="muted"><Who id={d.post.authorId} /> · {fmt(d.post.createdAt)}</p>
          <p className="prose">{d.body}</p>

          <h2>{d.comments.length} {d.comments.length === 1 ? 'comment' : 'comments'}</h2>
          <Notice error={error} />
          {d.comments.map((c) => (
            <div className="row static" key={c.id}>
              <div>
                <p className="prose">{c.body}</p>
                <small className="muted"><Who id={c.authorId} /> · {fmt(c.createdAt)}</small>
              </div>
              {c.authorId === user.id && (
                <button className="btn ghost" disabled={busy} onClick={() => removeComment(c.id)}>Delete</button>
              )}
            </div>
          ))}
          <form className="panel form" onSubmit={comment}>
            <Field label="Add a comment">
              <textarea required rows={3} maxLength={5000} {...bind('body')} />
            </Field>
            <div className="actions">
              <button className="btn primary" disabled={busy}>Comment</button>
            </div>
          </form>
        </>
      )}
    </>
  );
}
