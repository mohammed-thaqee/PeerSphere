import { useEffect, useState } from 'react';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Field, Notice, PageHead, Tag, splitList, useAction, useForm } from '../ui.jsx';

function toForm(u) {
  return {
    fullName: u.fullName || '',
    department: u.department || '',
    academicYear: u.academicYear ?? '',
    graduationYear: u.graduationYear ?? '',
    bio: u.bio || '',
    currentOrganization: u.currentOrganization || '',
    professionalDomain: u.professionalDomain || '',
    experience: u.experience || '',
    willingToMentor: Boolean(u.willingToMentor),
    skills: (u.skills || []).join(', '),
    interests: (u.interests || []).join(', '),
  };
}

function PasswordForm() {
  const [v, bind, setV] = useForm({ currentPassword: '', newPassword: '' });
  const { run, busy, error } = useAction();
  const [done, setDone] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setDone(false);
    await run(async () => {
      await api('/api/users/me/password', { method: 'PUT', body: v });
      setV({ currentPassword: '', newPassword: '' });
      setDone(true);
    });
  };

  return (
    <form className="panel form" onSubmit={submit}>
      <h2>Change password</h2>
      <div className="grid2">
        <Field label="Current password">
          <input type="password" required autoComplete="current-password" {...bind('currentPassword')} />
        </Field>
        <Field label="New password" hint="At least 8 characters.">
          <input type="password" required minLength={8} autoComplete="new-password" {...bind('newPassword')} />
        </Field>
      </div>
      <Notice error={error} />
      {done && <p className="ok-note">Password changed.</p>}
      <div className="actions">
        <button className="btn" disabled={busy}>Change password</button>
      </div>
    </form>
  );
}

export default function Profile() {
  const { user, updateUser } = useAuth();
  const [v, bind, setV] = useForm(toForm(user));
  const { run, busy, error } = useAction();
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    setV(toForm(user));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user.id]);

  const submit = async (e) => {
    e.preventDefault();
    setSaved(false);
    const updated = await run(() =>
      api('/api/users/me/profile', {
        method: 'PUT',
        body: {
          fullName: v.fullName.trim(),
          department: v.department.trim() || null,
          academicYear: v.academicYear === '' ? null : Number(v.academicYear),
          graduationYear: v.graduationYear === '' ? null : Number(v.graduationYear),
          bio: v.bio.trim() || null,
          currentOrganization: v.currentOrganization.trim() || null,
          professionalDomain: v.professionalDomain.trim() || null,
          experience: v.experience.trim() || null,
          willingToMentor: v.willingToMentor,
          skills: splitList(v.skills),
          interests: splitList(v.interests),
        },
      }),
    );
    if (updated) {
      updateUser(updated);
      setSaved(true);
    }
  };

  const isAlumni = user.roles?.includes('ALUMNI');

  return (
    <>
      <PageHead title="My profile" sub={user.email}>
        {user.roles?.map((r) => <Tag key={r}>{r.toLowerCase()}</Tag>)}
      </PageHead>

      <form className="panel form" onSubmit={submit}>
        <Field label="Full name">
          <input required maxLength={100} {...bind('fullName')} />
        </Field>
        <div className="grid2">
          <Field label="Department">
            <input maxLength={100} {...bind('department')} />
          </Field>
          <Field label="Academic year (1 to 6)">
            <input type="number" min={1} max={6} {...bind('academicYear')} />
          </Field>
        </div>
        {isAlumni && (
          <div className="grid2">
            <Field label="Graduation year">
              <input type="number" min={1950} max={2100} {...bind('graduationYear')} />
            </Field>
            <Field label="Current organisation">
              <input maxLength={150} {...bind('currentOrganization')} />
            </Field>
            <Field label="Professional domain">
              <input maxLength={150} {...bind('professionalDomain')} />
            </Field>
          </div>
        )}
        <Field label="About you">
          <textarea rows={3} maxLength={1000} {...bind('bio')} />
        </Field>
        {isAlumni && (
          <Field label="Experience">
            <textarea rows={3} maxLength={2000} {...bind('experience')} />
          </Field>
        )}
        <Field label="Skills" hint="Separate with commas. Mentor search matches these exactly.">
          <input {...bind('skills')} />
        </Field>
        <Field label="Interests" hint="Separate with commas.">
          <input {...bind('interests')} />
        </Field>
        <label className="check">
          <input
            type="checkbox"
            checked={v.willingToMentor}
            onChange={(e) => setV((s) => ({ ...s, willingToMentor: e.target.checked }))}
          />
          <span>I am willing to mentor other members</span>
        </label>
        <Notice error={error} />
        {saved && <p className="ok-note">Profile saved.</p>}
        <div className="actions">
          <button className="btn primary" disabled={busy}>{busy ? 'Saving…' : 'Save profile'}</button>
        </div>
      </form>

      <PasswordForm />
    </>
  );
}
