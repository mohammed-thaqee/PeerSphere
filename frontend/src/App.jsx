import { Navigate, NavLink, Outlet, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import { Avatar } from './ui.jsx';
import Login from './pages/Login.jsx';
import Register from './pages/Register.jsx';
import Home from './pages/Home.jsx';
import Questions from './pages/Questions.jsx';
import QuestionDetail from './pages/QuestionDetail.jsx';
import Classes from './pages/Classes.jsx';
import ClassDetail from './pages/ClassDetail.jsx';
import Communities from './pages/Communities.jsx';
import CommunityDetail from './pages/CommunityDetail.jsx';
import PostDetail from './pages/PostDetail.jsx';
import EventDetail from './pages/EventDetail.jsx';
import Mentorship from './pages/Mentorship.jsx';
import Leaderboard from './pages/Leaderboard.jsx';
import Volunteering from './pages/Volunteering.jsx';
import OpportunityDetail from './pages/OpportunityDetail.jsx';
import Admin from './pages/Admin.jsx';
import Profile from './pages/Profile.jsx';
import Person from './pages/Person.jsx';

function Logo() {
  return (
    <svg width="30" height="30" viewBox="0 0 32 32" aria-hidden="true">
      <circle cx="16" cy="16" r="9" fill="var(--brand-bright)" />
      <circle cx="25" cy="9" r="4" fill="var(--gold)" />
    </svg>
  );
}

function Shell() {
  const { user, signedIn, logout, hasRole } = useAuth();
  const location = useLocation();
  if (!signedIn) return <Navigate to="/login" state={{ from: location.pathname }} replace />;

  const links = [
    ['/', 'Home'],
    ['/questions', 'Questions'],
    ['/classes', 'Classes'],
    ['/communities', 'Communities'],
    ['/mentorship', 'Mentorship'],
    ['/volunteering', 'Volunteering'],
    ['/leaderboard', 'Leaderboard'],
  ];
  if (hasRole('ADMIN', 'COORDINATOR')) links.push(['/admin', 'Admin']);

  return (
    <div className="shell">
      <aside className="side">
        <NavLink to="/" className="brand">
          <Logo />
          <span>PeerSphere</span>
        </NavLink>
        <nav aria-label="Main">
          {links.map(([to, label]) => (
            <NavLink key={to} to={to} end={to === '/'}>
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="me">
          <NavLink to="/profile" className="me-link">
            <Avatar name={user?.fullName} size={34} />
            <span>
              <strong>{user?.fullName}</strong>
              <small>My profile</small>
            </span>
          </NavLink>
          <button className="btn ghost light" onClick={logout}>
            Sign out
          </button>
        </div>
      </aside>
      <main className="main">
        <div className="page">
          <Outlet />
        </div>
      </main>
    </div>
  );
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route element={<Shell />}>
        <Route index element={<Home />} />
        <Route path="questions" element={<Questions />} />
        <Route path="questions/:id" element={<QuestionDetail />} />
        <Route path="classes" element={<Classes />} />
        <Route path="classes/:id" element={<ClassDetail />} />
        <Route path="communities" element={<Communities />} />
        <Route path="communities/:id" element={<CommunityDetail />} />
        <Route path="posts/:id" element={<PostDetail />} />
        <Route path="events/:id" element={<EventDetail />} />
        <Route path="mentorship" element={<Mentorship />} />
        <Route path="volunteering" element={<Volunteering />} />
        <Route path="volunteering/:id" element={<OpportunityDetail />} />
        <Route path="leaderboard" element={<Leaderboard />} />
        <Route path="admin" element={<Admin />} />
        <Route path="profile" element={<Profile />} />
        <Route path="people/:id" element={<Person />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
