import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { Field, Notice, useAction, useForm } from '../ui.jsx';

export default function Login() {
  const { login, signedIn } = useAuth();
  const nav = useNavigate();
  const location = useLocation();
  const [v, bind] = useForm({ email: '', password: '' });
  const { run, busy, error } = useAction();

  if (signedIn) return <Navigate to="/" replace />;

  const submit = async (e) => {
    e.preventDefault();
    const ok = await run(async () => {
      await login(v.email.trim(), v.password);
      return true;
    });
    if (ok) nav(location.state?.from || '/', { replace: true });
  };

  return (
    <div className="auth">
      <section className="auth-intro">
        <svg width="56" height="56" viewBox="0 0 32 32" aria-hidden="true">
          <circle cx="16" cy="16" r="9" fill="var(--brand-bright)" />
          <circle cx="25" cy="9" r="4" fill="var(--gold)" />
        </svg>
        <h1>PeerSphere</h1>
        <p>Ask a question, teach a class, find a mentor. Every bit of help earns points.</p>
      </section>
      <form className="auth-form" onSubmit={submit}>
        <h2>Sign in</h2>
        <Field label="Email">
          <input type="email" autoComplete="username" required {...bind('email')} />
        </Field>
        <Field label="Password">
          <input type="password" autoComplete="current-password" required {...bind('password')} />
        </Field>
        <Notice error={error} />
        <button className="btn primary" disabled={busy}>
          {busy ? 'Signing in…' : 'Sign in'}
        </button>
        <p className="muted">
          New here? <Link to="/register">Create an account</Link>
        </p>
      </form>
    </div>
  );
}
