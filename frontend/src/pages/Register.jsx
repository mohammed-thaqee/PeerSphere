import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Field, Notice, useAction, useForm } from '../ui.jsx';

export default function Register() {
  const { login, signedIn } = useAuth();
  const nav = useNavigate();
  const [v, bind] = useForm({ fullName: '', email: '', password: '', accountType: 'STUDENT' });
  const { run, busy, error } = useAction();
  const [pending, setPending] = useState(false);

  if (signedIn) return <Navigate to="/" replace />;

  const submit = async (e) => {
    e.preventDefault();
    await run(async () => {
      const user = await api('/api/auth/register', {
        method: 'POST',
        body: { ...v, email: v.email.trim(), fullName: v.fullName.trim() },
      });
      if (user.status === 'ACTIVE') {
        await login(v.email.trim(), v.password);
        nav('/profile', { replace: true });
      } else {
        setPending(true);
      }
    });
  };

  if (pending) {
    return (
      <div className="auth single">
        <div className="auth-form">
          <h2>Account created</h2>
          <p>
            An administrator needs to approve alumni accounts before you can sign in. Try again once
            you have been approved.
          </p>
          <Link className="btn primary" to="/login">
            Back to sign in
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="auth">
      <section className="auth-intro">
        <h1>Join PeerSphere</h1>
        <p>Students sign up with their college email and can start right away. Alumni are approved by an administrator.</p>
      </section>
      <form className="auth-form" onSubmit={submit}>
        <h2>Create an account</h2>
        <Field label="Full name">
          <input required maxLength={100} autoComplete="name" {...bind('fullName')} />
        </Field>
        <Field label="I am a">
          <select {...bind('accountType')}>
            <option value="STUDENT">Student</option>
            <option value="ALUMNI">Alumnus or alumna</option>
          </select>
        </Field>
        <Field label="Email" hint={v.accountType === 'STUDENT' ? 'Use your college email address.' : undefined}>
          <input type="email" required autoComplete="username" {...bind('email')} />
        </Field>
        <Field label="Password" hint="At least 8 characters.">
          <input type="password" required minLength={8} autoComplete="new-password" {...bind('password')} />
        </Field>
        <Notice error={error} />
        <button className="btn primary" disabled={busy}>
          {busy ? 'Creating…' : 'Create account'}
        </button>
        <p className="muted">
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </form>
    </div>
  );
}
