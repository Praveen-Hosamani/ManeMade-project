import React, { useState, useEffect, useRef } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import '../styles/navbar.css';
import LoginModal from './LoginModal';

const TAB_ACCOUNT_KEY = 'manemade_tab_account';

const getTabAccount = () => {
  const savedAccount = sessionStorage.getItem(TAB_ACCOUNT_KEY);
  return savedAccount ? JSON.parse(savedAccount) : null;
};

const Navbar = ({ cartCount }) => {
  const [searchQuery, setSearchQuery] = useState('');
  const [products, setProducts] = useState([]);
  const [filteredProducts, setFilteredProducts] = useState([]);
  const [showDropdown, setShowDropdown] = useState(false);
  const [showProfileDropdown, setShowProfileDropdown] = useState(false);
  const [showLoginDropdown, setShowLoginDropdown] = useState(false);
  const [isLoginModalOpen, setIsLoginModalOpen] = useState(false);
  const [user, setUser] = useState(() => {
    const savedUser = localStorage.getItem('manemade_user');
    return savedUser ? JSON.parse(savedUser) : null;
  });
  const [tabAccount, setTabAccount] = useState(getTabAccount);
  const [sessionAccount, setSessionAccount] = useState(null);
  const dropdownRef = useRef(null);
  const loginDropdownRef = useRef(null);
  const navigate = useNavigate();
  const location = useLocation();
  const activeAccount = tabAccount
    ? tabAccount.role === 'ANONYMOUS' ? null : tabAccount
    : sessionAccount || user;
  const accountRole = activeAccount?.role === 'SELLER' && activeAccount.firstName && !activeAccount.sellerName
    ? 'CUSTOMER'
    : activeAccount?.role || (!tabAccount && !sessionAccount && user ? 'CUSTOMER' : null);
  const accountName = accountRole === 'ADMIN'
    ? 'Admin'
    : accountRole === 'SELLER'
      ? activeAccount.name || activeAccount.sellerName || activeAccount.email?.split('@')[0] || 'Seller'
      : activeAccount?.firstName || 'Customer';
  const isCustomerAccount = accountRole === 'CUSTOMER'

  // Fetch all products for search
  useEffect(() => {
    fetch('http://localhost:8080/api/products')
      .then(res => res.json())
      .then(data => setProducts(data))
      .catch(err => console.error('Error fetching products for navbar:', err));
  }, []);

  useEffect(() => {
    let isCurrent = true;
    const refreshSessionAccount = async () => {
      const savedTabAccount = getTabAccount();
      if (savedTabAccount) {
        setTabAccount(savedTabAccount);
        setSessionAccount(null);
        return;
      }

      try {
        const adminResponse = await fetch('http://localhost:8080/api/admin/session', {
          credentials: 'include'
        });
        if (!isCurrent) return;
        if (adminResponse.ok) {
          setSessionAccount({ role: 'ADMIN' });
          return;
        }

        const sellerResponse = await fetch('http://localhost:8080/api/auth/seller/session', {
          credentials: 'include'
        });
        if (!isCurrent) return;
        if (sellerResponse.ok) {
          const seller = await sellerResponse.json();
          setSessionAccount({
            role: 'SELLER',
            name: seller.sellerName || seller.email?.split('@')[0] || 'Seller'
          });
          return;
        }

        setSessionAccount(null);
      } catch (error) {
        console.error('Error checking navbar login session:', error);
      }
    };

    refreshSessionAccount();
    window.addEventListener('manemade-auth-change', refreshSessionAccount);
    return () => {
      isCurrent = false;
      window.removeEventListener('manemade-auth-change', refreshSessionAccount);
    };
  }, [location.pathname]);

  // Close dropdown when clicking outside
  useEffect(() => {
    const handleClickOutside = (event) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
        setShowDropdown(false);
      }
      if (loginDropdownRef.current && !loginDropdownRef.current.contains(event.target)) {
        setShowLoginDropdown(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  // Handle Search Filtering
  const handleInputChange = (e) => {
    const query = e.target.value;
    setSearchQuery(query);

    if (query.trim() !== '') {
      const filtered = products.filter((product) =>
        product.name.toLowerCase().includes(query.toLowerCase())
      );
      setFilteredProducts(filtered);
      setShowDropdown(true);
    } else {
      setShowDropdown(false);
    }
  };

  const handleItemClick = (productId) => {
    setShowDropdown(false);
    setSearchQuery('');
    
    const scrollToProduct = () => {
      const element = document.getElementById(`product-${productId}`);
      if (element) {
        // Offset for the fixed header
        const headerOffset = 100;
        const elementPosition = element.getBoundingClientRect().top;
        const offsetPosition = elementPosition + window.pageYOffset - headerOffset;
        
        window.scrollTo({
           top: offsetPosition,
           behavior: "smooth"
        });

        element.classList.add('search-highlight');
        setTimeout(() => {
          element.classList.remove('search-highlight');
        }, 2000);
      }
    };

    // If not on home page, navigate home first
    if (window.location.pathname !== '/') {
      navigate('/');
      setTimeout(scrollToProduct, 100);
    } else {
      scrollToProduct();
    }
  };

  const handleLogout = () => {
    if (accountRole === 'ADMIN' || accountRole === 'SELLER') {
      const logoutUrl = accountRole === 'ADMIN'
        ? 'http://localhost:8080/api/admin/logout'
        : 'http://localhost:8080/api/auth/seller/logout';
      fetch(logoutUrl, {
        method: 'POST',
        credentials: 'include'
      })
        .then((response) => {
          if (!response.ok) {
            throw new Error(`Logout failed (HTTP ${response.status}).`);
          }
          const anonymousAccount = { role: 'ANONYMOUS' };
          sessionStorage.setItem(TAB_ACCOUNT_KEY, JSON.stringify(anonymousAccount));
          setTabAccount(anonymousAccount);
          setSessionAccount(null);
          setShowProfileDropdown(false);
        })
        .catch((error) => console.error('Error ending login session:', error));
      return;
    }

    localStorage.removeItem('manemade_user');
    const anonymousAccount = { role: 'ANONYMOUS' };
    sessionStorage.setItem(TAB_ACCOUNT_KEY, JSON.stringify(anonymousAccount));
    setTabAccount(anonymousAccount);
    setUser(null);
    setShowProfileDropdown(false);
    navigate('/');
  };

  return (
    <nav className="navbar">
      <Link to="/" className="navbar-logo">
        <img src="/Items/ManeMade-logo.png" alt="ManeMade Logo" />
      </Link>

      <div className="navbar-search" ref={dropdownRef}>
        <div className={`search-input-wrapper ${searchQuery.length > 0 ? 'search-active' : ''}`}>
          <input
            type="text"
            className="search-input"
            placeholder="Search products..."
            value={searchQuery}
            onChange={handleInputChange}
            onFocus={() => searchQuery.trim() !== '' && setShowDropdown(true)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && filteredProducts.length > 0) {
                handleItemClick(filteredProducts[0].id);
              }
            }}
          />
          <button className="search-button" onClick={() => {
              if (filteredProducts.length > 0) {
                handleItemClick(filteredProducts[0].id);
              }
          }}>
            <svg viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg">
              <circle cx="10" cy="10" r="8"></circle>
              <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
            </svg>
          </button>

          {/* Search Results Dropdown */}
          {showDropdown && filteredProducts.length > 0 && (
            <div className="search-results-dropdown">
              <ul className="results-list">
                {filteredProducts.map((product) => (
                  <li 
                    key={product.id} 
                    className="result-item"
                    onClick={() => handleItemClick(product.id)}
                  >
                    <img src={product.image} alt={product.name} className="result-thumb" />
                    <div className="result-info">
                      <span className="result-name">{product.name}</span>
                      <span className="result-price">₹{product.price}</span>
                    </div>
                  </li>
                ))}
              </ul>
            </div>
          )}
          
          {showDropdown && filteredProducts.length === 0 && (
            <div className="search-results-dropdown no-results">
              No products found
            </div>
          )}
        </div>
      </div>

      <div className="navbar-actions">
        {activeAccount ? (
          <div 
            className="user-profile-container" 
            onMouseEnter={() => setShowProfileDropdown(true)}
            onMouseLeave={() => setShowProfileDropdown(false)}
          >
            <div className="user-profile">
              <div className="profile-icon-wrapper">
                <svg className="profile-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5">
                  <path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"></path>
                  <circle cx="12" cy="7" r="4"></circle>
                </svg>
              </div>
              <span className="user-name">{accountName}</span>
              <svg className={`chevron-icon ${showProfileDropdown ? 'rotate' : ''}`} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3">
                <path d="m6 9 6 6 6-6"></path>
              </svg>
            </div>

            {showProfileDropdown && (
              <div className="profile-dropdown">
                <Link to="/profile" className="dropdown-item">
                  <div className="item-icon profile">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"></path><circle cx="12" cy="7" r="4"></circle></svg>
                  </div>
                  <span>My Profile</span>
                </Link>
                {isCustomerAccount && (
                  <Link to="/my-orders" className="dropdown-item">
                    <div className="item-icon orders">
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4Z"></path><path d="M3 6h18"></path><path d="M16 10a4 4 0 0 1-8 0"></path></svg>
                    </div>
                    <span>My Orders</span>
                  </Link>
                )}
                {accountRole === 'ADMIN' && (
                  <Link to="/admin" className="dropdown-item">
                    <div className="item-icon admin">
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect><line x1="3" y1="9" x2="21" y2="9"></line><line x1="9" y1="21" x2="9" y2="9"></line></svg>
                    </div>
                    <span>Admin Panel</span>
                  </Link>
                )}
                <div className="dropdown-divider"></div>
                <button onClick={handleLogout} className="dropdown-item logout-item">
                  <div className="item-icon logout">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path><polyline points="16 17 21 12 16 7"></polyline><line x1="21" y1="12" x2="9" y2="12"></line></svg>
                  </div>
                  <span>Logout</span>
                </button>
              </div>
            )}
          </div>
        ) : (
          <div
            className="login-dropdown-container"
            ref={loginDropdownRef}
            onPointerEnter={(event) => {
              if (event.pointerType === 'mouse') setShowLoginDropdown(true);
            }}
            onPointerLeave={(event) => {
              if (event.pointerType === 'mouse') setShowLoginDropdown(false);
            }}
            onKeyDown={(event) => {
              if (event.key === 'Escape') {
                setShowLoginDropdown(false);
                event.target.blur();
              }
            }}
            onBlur={(event) => {
              if (!event.currentTarget.contains(event.relatedTarget)) {
                setShowLoginDropdown(false);
              }
            }}
          >
            <button
              type="button"
              className="action-btn login-dropdown-trigger"
              aria-haspopup="true"
              aria-expanded={showLoginDropdown}
              onClick={() => setShowLoginDropdown((isOpen) => !isOpen)}
            >
              Login
              <svg className={`chevron-icon ${showLoginDropdown ? 'rotate' : ''}`} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" aria-hidden="true">
                <path d="m6 9 6 6 6-6"></path>
              </svg>
            </button>
            <div className={`login-dropdown${showLoginDropdown ? ' is-open' : ''}`} role="menu">
              <button
                type="button"
                className="dropdown-item"
                role="menuitem"
                onClick={() => {
                  setShowLoginDropdown(false);
                  setIsLoginModalOpen(true);
                }}
              >
                <span className="item-icon customer-login-icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="12" cy="8" r="5"></circle>
                    <path d="M20 21a8 8 0 0 0-16 0"></path>
                  </svg>
                </span>
                <span>Customer Login</span>
              </button>
              <Link
                to="/seller-login"
                className="dropdown-item"
                role="menuitem"
                onClick={() => setShowLoginDropdown(false)}
              >
                <span className="item-icon seller-dropdown-icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M15 21v-5a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v5"></path>
                    <path d="M17.774 10.31a1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.451 0 1.12 1.12 0 0 0-1.548 0 2.5 2.5 0 0 1-3.452 0 1.12 1.12 0 0 0-1.549 0 2.5 2.5 0 0 1-3.77-3.248l2.889-4.184A2 2 0 0 1 7 2h10a2 2 0 0 1 1.653.873l2.895 4.192a2.5 2.5 0 0 1-3.774 3.244"></path>
                    <path d="M4 10.95V19a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8.05"></path>
                  </svg>
                </span>
                <span>Seller Login</span>
              </Link>
              <Link
                to="/admin"
                className="dropdown-item"
                role="menuitem"
                onClick={() => setShowLoginDropdown(false)}
              >
                <span className="item-icon admin-login-icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z"></path>
                    <path d="m9 12 2 2 4-4"></path>
                  </svg>
                </span>
                <span>Admin Login</span>
              </Link>
            </div>
          </div>
        )}
        <Link to="/cart" className="action-btn cart-btn">
          Cart
          <div className="cart-icon-wrapper">
            <svg className="cart-icon" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg">
              <circle cx="9" cy="21" r="1"></circle>
              <circle cx="20" cy="21" r="1"></circle>
              <path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6"></path>
            </svg>
            {cartCount > 0 && <span className="cart-badge">{cartCount}</span>}
          </div>
        </Link>
      </div>

      <LoginModal 
        isOpen={isLoginModalOpen} 
        onClose={() => setIsLoginModalOpen(false)} 
        onLoginSuccess={(userData) => {
          const customerAccount = { ...userData, role: 'CUSTOMER' };
          setUser(customerAccount);
          setTabAccount(customerAccount);
          setSessionAccount(null);
          localStorage.setItem('manemade_user', JSON.stringify(customerAccount));
          sessionStorage.setItem(TAB_ACCOUNT_KEY, JSON.stringify(customerAccount));
        }}
      />
    </nav>
  );
};

export default Navbar;
