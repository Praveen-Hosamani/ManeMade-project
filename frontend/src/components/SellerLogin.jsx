import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import '../styles/loginModal.css';
import '../styles/sellerLogin.css';

const getApiErrorMessage = (response, data) => {
  if (response.status === 404) {
    return 'Seller login API not found. Restart the backend with the latest changes.';
  }
  if (response.status >= 500) {
    return 'Seller login encountered a server error. Check the backend logs.';
  }
  return data.message || 'Unable to log in. Please try again.';
};

const SellerLogin = () => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const handleLogin = async (event) => {
    event.preventDefault();
    setLoading(true);
    setError('');

    try {
      const response = await fetch('http://localhost:8080/api/auth/seller/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ email, password })
      });
      const data = await response.json().catch(() => ({}));

      if (response.ok) {
        const sessionResponse = await fetch('http://localhost:8080/api/auth/seller/session', {
          credentials: 'include'
        });
        const seller = await sessionResponse.json().catch(() => ({}));
        if (!sessionResponse.ok) {
          throw new Error(seller.message || 'Unable to load your Seller profile after login.');
        }
        sessionStorage.setItem('manemade_tab_account', JSON.stringify({
          ...seller,
          role: 'SELLER',
          name: seller.sellerName || seller.email?.split('@')[0] || 'Seller'
        }));
        window.dispatchEvent(new Event('manemade-auth-change'));
        navigate('/seller-dashboard', { replace: true });
      } else {
        setError(getApiErrorMessage(response, data));
      }
    } catch (requestError) {
      setError(requestError.message || 'Unable to connect. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <main className="seller-login-page">
      <section className="modal-content seller-login-card" aria-labelledby="seller-login-title">
        <Link to="/seller-login" className="close-btn" aria-label="Back to seller options">&times;</Link>
        <div className="seller-login-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <path d="M15 21v-5a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5"></path>
            <path d="M17.774 10.31a1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.451 0 1.12 1.12 0 0 0-1.548 0 2.5 2.5 0 0 1-3.452 0 1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.77-3.248l2.889-4.184A2 2 0 0 1 7 2h10a2 2 0 0 1 1.653.873l2.895 4.192a2.5 2.5 0 0 1-3.774 3.244"></path>
            <path d="M4 10.95V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8.05"></path>
          </svg>
        </div>
        <h2 id="seller-login-title">Seller Login</h2>
        <div className="login-step">
          <p>Sign in to your approved seller account.</p>
          <form onSubmit={handleLogin}>
            <div className="input-group">
              <label htmlFor="seller-email">Email Address</label>
              <input
                id="seller-email"
                type="email"
                autoComplete="username"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="name@example.com"
                required
              />
            </div>
            <div className="input-group">
              <label htmlFor="seller-password">Password</label>
              <input
                id="seller-password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
              />
            </div>
            {error && <p className="error-msg" role="alert">{error}</p>}
            <button type="submit" className="primary-btn" disabled={loading}>
              {loading ? 'Signing in...' : 'Login'}
            </button>
          </form>
        </div>
      </section>
    </main>
  );
};

export default SellerLogin;
