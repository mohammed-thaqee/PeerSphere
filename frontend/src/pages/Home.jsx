import { Link } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { EVENT_LABELS, Empty, Loading, PageHead, Tag, fmt, fmtDay, minutesLabel, useFetch } from '../ui.jsx';

const MILESTONES = [100, 500, 1000];

function nextMilestone(points) {
  return MILESTONES.find((m) => m > points) ?? Math.ceil((points + 1) / 500) * 500;
}

/** The ring fills toward the next points badge. */
function PointsRing({ points, rank }) {
  const target = nextMilestone(points);
  const radius = 62;
  const circumference = 2 * Math.PI * radius;
  const filled = Math.min(points / target, 1) * circumference;
  return (
    <div className="ring" role="img" aria-label={`${points} points, ${target - points} to go to ${target}`}>
      <svg viewBox="0 0 160 160" width="190" height="190">
        <circle cx="80" cy="80" r={radius} className="ring-track" />
        <circle
          cx="80"
          cy="80"
          r={radius}
          className="ring-fill"
          strokeDasharray={`${filled} ${circumference}`}
          transform="rotate(-90 80 80)"
        />
      </svg>
      <div className="ring-text">
        <strong>{points}</strong>
        <span>points</span>
        {rank ? <small>Rank {rank}</small> : <small>No rank yet</small>}
      </div>
    </div>
  );
}

export default function Home() {
  const { user } = useAuth();
  const me = useFetch(() => api('/api/contributions/me'), []);
  const history = useFetch(() => api('/api/contributions/me/history'), []);
  const open = useFetch(() => api('/api/questions', { params: { solved: false, sort: 'RECENT' } }), []);
  const classes = useFetch(() => api('/api/classes', { params: { status: 'SCHEDULED' } }), []);

  const p = me.data;
  const stats = p && [
    ['Accepted answers', p.acceptedAnswers],
    ['Classes taught', p.classesConducted],
    ['Mentorships done', p.mentorshipsCompleted],
    ['Events organised', p.eventsOrganized],
    ['Volunteering', minutesLabel(p.verifiedVolunteeringMinutes)],
  ];

  return (
    <>
      <PageHead title={`Hello, ${user.fullName.split(' ')[0]}`} sub="Here is where you stand and what needs help today." />

      <Loading state={me} />
      {p && (
        <section className="summary">
          <PointsRing points={p.totalPoints} rank={p.rank} />
          <div>
            <dl className="stats">
              {stats.map(([label, value]) => (
                <div key={label}>
                  <dt>{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
            <div className="badges">
              {p.achievements.length === 0 ? (
                <p className="muted">Badges you earn will show up here. Your first one is one accepted answer away.</p>
              ) : (
                p.achievements.map((a) => (
                  <span className="badge" key={a.code} title={`Earned ${fmtDay(a.awardedAt)}`}>
                    {a.description}
                  </span>
                ))
              )}
            </div>
          </div>
        </section>
      )}

      <div className="two-col">
        <section>
          <h2>Questions waiting for an answer</h2>
          <Loading state={open} />
          {open.data?.items.length === 0 && <Empty title="Nothing unanswered">Every question has an accepted answer.</Empty>}
          {open.data?.items.slice(0, 5).map((q) => (
            <Link to={`/questions/${q.id}`} className="row" key={q.id}>
              <div>
                <strong>{q.title}</strong>
                <small className="muted">{q.answerCount} answers · asked {fmtDay(q.createdAt)}</small>
              </div>
            </Link>
          ))}
        </section>
        <section>
          <h2>Upcoming classes</h2>
          <Loading state={classes} />
          {classes.data?.items.length === 0 && <Empty title="No classes scheduled">Teach one from the Classes page.</Empty>}
          {classes.data?.items.slice(0, 5).map((c) => (
            <Link to={`/classes/${c.id}`} className="row" key={c.id}>
              <div>
                <strong>{c.title}</strong>
                <small className="muted">
                  {fmt(c.startsAt)} · {c.enrolledCount}/{c.capacity} enrolled
                </small>
              </div>
            </Link>
          ))}
        </section>
      </div>

      <section>
        <h2>Recent points</h2>
        <Loading state={history} />
        {history.data?.items.length === 0 && <Empty title="No points yet">Answer a question or join a class to get started.</Empty>}
        {history.data?.items.slice(0, 8).map((h, i) => (
          <div className="row static" key={i}>
            <div>
              <strong>{EVENT_LABELS[h.eventType] || h.eventType}</strong>
              <small className="muted">
                {fmt(h.occurredAt)}
                {h.note ? ` · ${h.note}` : ''}
              </small>
            </div>
            <Tag tone={h.points > 0 ? 'gold' : ''}>{h.points > 0 ? `+${h.points}` : 'Daily limit reached'}</Tag>
          </div>
        ))}
      </section>
    </>
  );
}
