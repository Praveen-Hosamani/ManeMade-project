import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import '../styles/loginModal.css';
import '../styles/sellerLogin.css';

const emptyForm = {
  sellerName: '',
  shopName: '',
  email: '',
  mobileNumber: '',
  shopAddress: '',
  shopCategory: '',
  password: '',
  confirmPassword: ''
};

const getRegistrationErrorMessage = (response, data) => {
  if (response.status === 404) {
    return 'Seller registration API is missing from the running backend. Restart the backend with the latest project code.';
  }
  if (response.status >= 500) {
    return 'The backend could not save your application. Check the database connection and backend logs.';
  }
  return data.message || 'Unable to submit your seller application.';
};

const SellerRegister = () => {
  const [form, setForm] = useState(emptyForm);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [submitted, setSubmitted] = useState(false);

  const updateField = (event) => {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (form.password !== form.confirmPassword) {
      setError('Password and confirmation do not match.');
      return;
    }

    setLoading(true);
    setError('');

    try {
      const response = await fetch('http://localhost:8080/api/seller-applications', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(form)
      });
      const data = await response.json().catch(() => ({}));

      if (response.ok) {
        setSubmitted(true);
      } else {
        setError(getRegistrationErrorMessage(response, data));
      }
    } catch {
      setError('Unable to connect to the backend. Check that it is running and try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <main className="seller-login-page seller-register-page">
      <section className="modal-content seller-login-card seller-register-card" aria-labelledby="seller-register-title">
        <Link to="/seller-login" className="close-btn" aria-label="Back to seller options">&times;</Link>
        {submitted ? (
          <div className="seller-registration-success" role="status">
            <div className="seller-login-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="m5 12 4 4L19 6"></path>
              </svg>
            </div>
            <h1 id="seller-register-title">Application Submitted</h1>
            <span className="seller-status-pill">Pending Approval</span>
            <p>Your seller application is with our Admin team. You can log in after it is approved.</p>
            <Link to="/seller-login/password" className="seller-login-home-link">Go to Seller Login</Link>
          </div>
        ) : (
          <>
            <div className="seller-login-icon" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <path d="M15 21v-5a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5"></path>
                <path d="M17.774 10.31a1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.451 0 1.12 1.12 0 0 0-1.548 0 2.5 2.5 0 0 1-3.452 0 1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.77-3.248l2.889-4.184A2 2 0 0 1 7 2h10a2 2 0 0 1 1.653.873l2.895 4.192a2.5 2.5 0 0 1-3.774 3.244"></path>
                <path d="M4 10.95V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8.05"></path>
              </svg>
            </div>
            <h1 id="seller-register-title">Register as Seller</h1>
            <p>Tell us about you and your shop. Applications require Admin approval.</p>
            <form onSubmit={handleSubmit}>
              <div className="seller-register-grid">
                <div className="input-group">
                  <label htmlFor="seller-name">Seller Name</label>
                  <input id="seller-name" name="sellerName" value={form.sellerName} onChange={updateField} required maxLength="150" />
                </div>
                <div className="input-group">
                  <label htmlFor="shop-name">Shop Name</label>
                  <input id="shop-name" name="shopName" value={form.shopName} onChange={updateField} required maxLength="150" />
                </div>
                <div className="input-group">
                  <label htmlFor="seller-register-email">Email Address</label>
                  <input id="seller-register-email" name="email" type="email" autoComplete="email" value={form.email} onChange={updateField} required />
                </div>
                <div className="input-group">
                  <label htmlFor="seller-mobile">Mobile Number</label>
                  <input id="seller-mobile" name="mobileNumber" type="tel" autoComplete="tel" value={form.mobileNumber} onChange={updateField} required minLength="7" maxLength="30" pattern="[+0-9() -]{7,30}" />
                </div>
                <div className="input-group seller-register-full-width">
                  <label htmlFor="shop-address">Shop Address</label>
                  <textarea id="shop-address" name="shopAddress" value={form.shopAddress} onChange={updateField} required rows="3" maxLength="1000" />
                </div>
                <div className="input-group seller-register-full-width">
                  <label htmlFor="shop-category">Shop Category</label>
                  <input id="shop-category" name="shopCategory" value={form.shopCategory} onChange={updateField} required maxLength="100" placeholder="e.g. Grocery, Produce, Handmade" />
                </div>
                <div className="input-group">
                  <label htmlFor="seller-register-password">Password</label>
                  <input
                    id="seller-register-password"
                    name="password"
                    type="password"
                    autoComplete="new-password"
                    value={form.password}
                    onChange={updateField}
                    required
                    minLength="8"
                    maxLength="72"
                  />
                </div>
                <div className="input-group">
                  <label htmlFor="seller-confirm-password">Confirm Password</label>
                  <input
                    id="seller-confirm-password"
                    name="confirmPassword"
                    type="password"
                    autoComplete="new-password"
                    value={form.confirmPassword}
                    onChange={updateField}
                    required
                    minLength="8"
                    maxLength="72"
                  />
                </div>
              </div>
              {error && <p className="error-msg" role="alert">{error}</p>}
              <button type="submit" className="primary-btn seller-register-submit" disabled={loading}>
                {loading ? 'Submitting...' : 'Submit for Approval'}
              </button>
            </form>
          </>
        )}
      </section>
    </main>
  );
};

export default SellerRegister;
