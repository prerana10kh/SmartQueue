import { BrowserRouter, Route, Routes } from 'react-router-dom';
import Navbar from './components/Navbar';
import CustomerDashboard from './pages/CustomerDashboard';
import GenerateTokenPage from './pages/GenerateTokenPage';
import LiveQueuePage from './pages/LiveQueuePage';
import AdminDashboard from './pages/AdminDashboard';
import TokenHistoryPage from './pages/TokenHistoryPage';

export default function App() {
  return (
    <BrowserRouter>
      <div className="app-shell">
        <Navbar />
        <main className="main-content">
          <Routes>
            <Route path="/" element={<CustomerDashboard />} />
            <Route path="/generate" element={<GenerateTokenPage />} />
            <Route path="/live" element={<LiveQueuePage />} />
            <Route path="/admin" element={<AdminDashboard />} />
            <Route path="/history" element={<TokenHistoryPage />} />
          </Routes>
        </main>
        <footer className="footer">
          SmartQueue &bull; Intelligent Virtual Queue Management System
        </footer>
      </div>
    </BrowserRouter>
  );
}

