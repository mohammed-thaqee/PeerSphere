import { useState } from 'react';
import { api } from '../api';
import { useAuth } from '../auth.jsx';
import { Avatar, Empty, Loading, PageHead, Pager, Who, useFetch, useName } from '../ui.jsx';

function Person({ id }) {
  const name = useName(id);
  return (
    <span className="person">
      <Avatar name={name || '?'} size={32} />
      <Who id={id} />
    </span>
  );
}

export default function Leaderboard() {
  const { user } = useAuth();
  const [page, setPage] = useState(0);
  const board = useFetch(() => api('/api/leaderboard', { params: { page } }), [page]);

  return (
    <>
      <PageHead title="Leaderboard" sub="Members ranked by contribution points. Equal points share a rank." />
      <Loading state={board} />
      {board.data?.items.length === 0 && <Empty title="No points awarded yet">Get an answer accepted to be the first.</Empty>}
      <ol className="board">
        {board.data?.items.map((e) => (
          <li key={e.userId} className={e.userId === user.id ? 'me' : ''}>
            <span className="rank">{e.rank}</span>
            <Person id={e.userId} />
            <strong className="pts">{e.totalPoints} pts</strong>
          </li>
        ))}
      </ol>
      <Pager data={board.data} onPage={setPage} />
    </>
  );
}
