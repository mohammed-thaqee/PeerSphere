import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from './api';
import { useAuth } from './auth.jsx';

/* ---------- data helpers ---------- */

export function useFetch(fn, deps) {
  const [state, setState] = useState({ loading: true, data: null, error: null });
  const [tick, setTick] = useState(0);
  useEffect(() => {
    let live = true;
    setState((s) => ({ ...s, loading: true, error: null }));
    fn()
      .then((data) => live && setState({ loading: false, data, error: null }))
      .catch((error) => live && setState({ loading: false, data: null, error }));
    return () => {
      live = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);
  return { ...state, reload: () => setTick((t) => t + 1) };
}

/** Runs a button action, tracks "busy" and keeps the last error. */
export function useAction() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const run = async (fn) => {
    setBusy(true);
    setError(null);
    try {
      return await fn();
    } catch (e) {
      setError(e);
      return undefined;
    } finally {
      setBusy(false);
    }
  };
  return { run, busy, error, setError };
}

export function useForm(initial) {
  const [values, setValues] = useState(initial);
  const bind = (key) => ({
    value: values[key] ?? '',
    onChange: (e) => setValues((v) => ({ ...v, [key]: e.target.value })),
  });
  return [values, bind, setValues];
}

export function useSubjects() {
  return useFetch(() => api('/api/subjects'), []);
}

/* ---------- people ---------- */

const names = new Map();
function lookup(id) {
  if (!names.has(id)) {
    names.set(
      id,
      api(`/api/users/${id}`)
        .then((u) => u.fullName)
        .catch(() => {
          names.delete(id);
          return 'Unknown member';
        }),
    );
  }
  return names.get(id);
}

export function useName(id) {
  const [name, setName] = useState(null);
  useEffect(() => {
    let live = true;
    if (id) lookup(id).then((n) => live && setName(n));
    return () => {
      live = false;
    };
  }, [id]);
  return name;
}

export function Who({ id, link = true }) {
  const { user } = useAuth();
  const name = useName(id);
  if (id === user?.id) return <span>You</span>;
  if (!name) return <span className="muted">…</span>;
  return link ? (
    <Link to={`/people/${id}`} className="who">
      {name}
    </Link>
  ) : (
    <span>{name}</span>
  );
}

export function Avatar({ name = '?', size = 36 }) {
  const initials = name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('');
  let hash = 0;
  for (const ch of name) hash = (hash * 31 + ch.charCodeAt(0)) % 360;
  return (
    <span
      className="avatar"
      style={{ width: size, height: size, fontSize: size * 0.38, '--hue': hash }}
      aria-hidden="true"
    >
      {initials}
    </span>
  );
}

/* ---------- formatting ---------- */

export function fmt(iso) {
  if (!iso) return '';
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}

export function fmtDay(iso) {
  if (!iso) return '';
  return new Date(iso).toLocaleDateString(undefined, { dateStyle: 'medium' });
}

export function toIso(localValue) {
  return localValue ? new Date(localValue).toISOString() : undefined;
}

export function minutesLabel(minutes) {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (!h) return `${m} min`;
  return m ? `${h} h ${m} min` : `${h} h`;
}

export const EVENT_LABELS = {
  AnswerAccepted: 'Answer accepted',
  ClassCompleted: 'Class taught',
  MentorshipCompleted: 'Mentorship completed',
  CommunityEventCompleted: 'Community event organised',
  VolunteeringApproved: 'Volunteering approved',
};

export function splitList(text) {
  return (text || '')
    .split(/[,\n]/)
    .map((s) => s.trim())
    .filter(Boolean);
}

/* ---------- small components ---------- */

export function PageHead({ title, sub, children }) {
  return (
    <header className="head">
      <div>
        <h1>{title}</h1>
        {sub && <p className="muted">{sub}</p>}
      </div>
      {children && <div className="head-actions">{children}</div>}
    </header>
  );
}

export function Notice({ error, children }) {
  if (!error && !children) return null;
  return (
    <p className="notice" role="alert">
      {children ?? error.message}
    </p>
  );
}

export function Loading({ state }) {
  if (state.loading && !state.data) return <p className="muted">Loading…</p>;
  if (state.error) return <Notice error={state.error} />;
  return null;
}

export function Empty({ title, children }) {
  return (
    <div className="empty">
      <strong>{title}</strong>
      {children && <p className="muted">{children}</p>}
    </div>
  );
}

export function Tag({ tone, children }) {
  return <span className={`tag ${tone || ''}`}>{children}</span>;
}

export function Pager({ data, onPage }) {
  if (!data || data.totalPages <= 1) return null;
  return (
    <nav className="pager" aria-label="Pages">
      <button className="btn ghost" disabled={data.page === 0} onClick={() => onPage(data.page - 1)}>
        Previous
      </button>
      <span className="muted">
        Page {data.page + 1} of {data.totalPages}
      </span>
      <button
        className="btn ghost"
        disabled={data.page + 1 >= data.totalPages}
        onClick={() => onPage(data.page + 1)}
      >
        Next
      </button>
    </nav>
  );
}

export function Tabs({ tabs, value, onChange }) {
  return (
    <div className="tabs" role="tablist">
      {tabs.map(([key, label]) => (
        <button
          key={key}
          role="tab"
          aria-selected={value === key}
          className={value === key ? 'on' : ''}
          onClick={() => onChange(key)}
        >
          {label}
        </button>
      ))}
    </div>
  );
}

export function Field({ label, hint, children }) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
      {hint && <small className="muted">{hint}</small>}
    </label>
  );
}

export function SubjectSelect({ subjects, allowAll, ...props }) {
  return (
    <select {...props}>
      {allowAll ? <option value="">All subjects</option> : <option value="">Choose a subject</option>}
      {(subjects || []).map((s) => (
        <option key={s.id} value={s.id}>
          {s.name}
        </option>
      ))}
    </select>
  );
}
