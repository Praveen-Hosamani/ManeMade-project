import React from 'react';
import { Link } from 'react-router-dom';
import '../styles/sellerLogin.css';

const SellerSelection = () => (
  <main className="seller-login-page">
    <section className="seller-selection-card" aria-labelledby="seller-selection-title">
      <div className="seller-login-icon" aria-hidden="true">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M15 21v-5a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5"></path>
          <path d="M17.774 10.31a1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.451 0 1.12 1.12 0 0 0-1.548 0 2.5 2.5 0 0 1-3.452 0 1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.77-3.248l2.889-4.184A2 2 0 0 1 7 2h10a2 2 0 0 1 1.653.873l2.895 4.192a2.5 2.5 0 0 1-3.774 3.244"></path>
          <path d="M4 10.95V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8.05"></path>
        </svg>
      </div>
      <h1 id="seller-selection-title">Sell with ManeMade</h1>
      <p>Choose how you would like to continue.</p>
      <div className="seller-selection-options">
        <Link className="seller-choice-card" to="/seller-register">
          <span className="seller-choice-icon register-choice-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <path d="M12 5v14"></path>
              <path d="M5 12h14"></path>
            </svg>
          </span>
          <span className="seller-choice-copy">
            <strong>Register as Seller</strong>
            <small>Apply to sell your products on ManeMade</small>
          </span>
          <span className="seller-choice-arrow" aria-hidden="true">›</span>
        </Link>
        <Link className="seller-choice-card" to="/seller-login/password">
          <span className="seller-choice-icon signin-choice-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"></path>
              <path d="m10 17 5-5-5-5"></path>
              <path d="M15 12H3"></path>
            </svg>
          </span>
          <span className="seller-choice-copy">
            <strong>Seller Login</strong>
            <small>Continue to your approved seller account</small>
          </span>
          <span className="seller-choice-arrow" aria-hidden="true">›</span>
        </Link>
      </div>
      <Link to="/" className="seller-selection-home-link">Back to ManeMade</Link>
    </section>
  </main>
);

export default SellerSelection;
