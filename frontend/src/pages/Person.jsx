import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Avatar, Loading, Tag, fmtDay, minutesLabel, useFetch } from '../ui.jsx';

export default function Person() {
  const { id } = useParams();
  const { user } = useAuth();
  const profile = useFetch(() => api(`/api/users/${id}`), [id]);
  const points = useFetch(() => api(`/api/contributions/users/${id}`), [id]);
  const p = profile.data;
  const c = points.data;

  return (
    <>
      <p><Link to="/leaderboard">← Leaderboard</Link></p>
      <Loading state={profile} />
      {p && (
        <>
          <header className="person-head">
            <Avatar name={p.fullName} size={72} />
            <div>
              <h1>{p.fullName}</h1>
              <p className="muted">
                {[p.department, p.academicYear ? `Year ${p.academicYear}` : null, p.currentOrganization]
                  .filter(Boolean)
                  .join(' · ')}
              </p>
              <div className="tags">
                {p.roles.map((r) => <Tag key={r}>{r.toLowerCase()}</Tag>)}
                {p.willingToMentor && <Tag tone="gold">Open to mentoring</Tag>}
              </div>
            </div>
          </header>
          {p.bio && <p className="prose">{p.bio}</p>}
          {p.experience && <p className="prose">{p.experience}</p>}
          {p.skills.length > 0 && (
            <p><strong>Skills</strong><br />{p.skills.map((s) => <Tag key={s}>{s}</Tag>)}</p>
          )}
          {p.interests.length > 0 && (
            <p><strong>Interests</strong><br />{p.interests.map((s) => <Tag key={s}>{s}</Tag>)}</p>
          )}
          {p.willingToMentor && p.id !== user.id && (
            <Link className="btn primary" to={`/mentorship?mentor=${p.id}`}>Ask for mentorship</Link>
          )}
        </>
      )}
      {c && (
        <section>
          <h2>Contributions</h2>
          <dl className="stats">
            <div><dt>Points</dt><dd>{c.totalPoints}</dd></div>
            <div><dt>Rank</dt><dd>{c.rank ?? '–'}</dd></div>
            <div><dt>Accepted answers</dt><dd>{c.acceptedAnswers}</dd></div>
            <div><dt>Classes taught</dt><dd>{c.classesConducted}</dd></div>
            <div><dt>Mentorships</dt><dd>{c.mentorshipsCompleted}</dd></div>
            <div><dt>Volunteering</dt><dd>{minutesLabel(c.verifiedVolunteeringMinutes)}</dd></div>
          </dl>
          <div className="badges">
            {c.achievements.map((a) => (
              <span className="badge" key={a.code} title={`Earned ${fmtDay(a.awardedAt)}`}>{a.description}</span>
            ))}
          </div>
        </section>
      )}
    </>
  );
}
