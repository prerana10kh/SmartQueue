import { useState } from 'react';
import { NavLink } from 'react-router-dom';

/**
 * Top navigation bar linking all five SmartQueue views with responsive mobile drawer.
 */
export default function Navbar() {
  const [menuOpen, setMenuOpen] = useState(false);
  const closeMenu = () => setMenuOpen(false);

  return (
    <header className="navbar">
      <div className="navbar-inner">
        <div className="navbar-top">
          <NavLink to="/" className="brand" onClick={closeMenu}>
            <span className="brand-badge">SQ</span>
            <span>SmartQueue</span>
          </NavLink>

          <button
            type="button"
            className="nav-toggle"
            aria-label="Toggle navigation menu"
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen((prev) => !prev)}
          >
            <span className="nav-toggle-bar" />
            <span className="nav-toggle-bar" />
            <span className="nav-toggle-bar" />
          </button>
        </div>

        <nav className={`nav-links ${menuOpen ? 'open' : ''}`}>
          <NavLink
            to="/"
            end
            onClick={closeMenu}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            Customer Dashboard
          </NavLink>
          <NavLink
            to="/generate"
            onClick={closeMenu}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            Get Token
          </NavLink>
          <NavLink
            to="/live"
            onClick={closeMenu}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            Live Queue
          </NavLink>
          <NavLink
            to="/admin"
            onClick={closeMenu}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            Admin Dashboard
          </NavLink>
          <NavLink
            to="/history"
            onClick={closeMenu}
            className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          >
            Token History
          </NavLink>
        </nav>
      </div>
    </header>
  );
}

