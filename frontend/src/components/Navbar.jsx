import { NavLink } from 'react-router-dom';

/**
 * Top navigation bar linking all five SmartQueue views.
 */
export default function Navbar() {
  return (
    <header className="navbar">
      <div className="navbar-inner">
        <NavLink to="/" className="brand">
          <span className="brand-badge">SQ</span>
          <span>SmartQueue</span>
        </NavLink>

        <nav className="nav-links">
          <NavLink to="/" end className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
            Customer Dashboard
          </NavLink>
          <NavLink to="/generate" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
            Get Token
          </NavLink>
          <NavLink to="/live" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
            Live Queue
          </NavLink>
          <NavLink to="/admin" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
            Admin Dashboard
          </NavLink>
          <NavLink to="/history" className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
            Token History
          </NavLink>
        </nav>
      </div>
    </header>
  );
}

