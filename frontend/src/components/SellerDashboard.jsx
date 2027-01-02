import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import '../styles/sellerDashboard.css';

const API = 'http://localhost:8080/api';

const emptyProduct = {
  name: '',
  image: '',
  category: '',
  description: '',
  price: '',
  weight: '',
  stockQuantity: ''
};

const navItems = [
  { id: 'overview', label: 'Dashboard Overview', icon: 'overview' },
  { id: 'profile', label: 'My Shop Profile', icon: 'shop' },
  { id: 'add-product', label: 'Add New Product', icon: 'add' },
  { id: 'products', label: 'My Products', icon: 'products' },
  { id: 'orders', label: 'Manage Orders', icon: 'orders' },
  { id: 'earnings', label: 'My Earnings', icon: 'earnings' }
];

const apiRequest = async (path, options = {}) => {
  const response = await fetch(`${API}${path}`, {
    credentials: 'include',
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...options.headers
    }
  });
  const data = response.status === 204 ? null : await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(data?.message || `Request failed (HTTP ${response.status}).`);
  }
  return data;
};

const Icon = ({ name }) => {
  const paths = {
    overview: <><path d="M3 3v18h18" /><path d="m19 9-5 5-4-4-3 3" /></>,
    shop: <><path d="M3 10h18" /><path d="M5 10V5h14v5" /><path d="M5 10v10h14V10" /><path d="M9 20v-6h6v6" /></>,
    add: <><path d="M12 5v14" /><path d="M5 12h14" /></>,
    products: <><path d="m12 3 9 5-9 5-9-5 9-5Z" /><path d="m3 12 9 5 9-5" /><path d="m3 16 9 5 9-5" /></>,
    orders: <><path d="M6 3h12l3 5v13H3V8l3-5Z" /><path d="M3 8h18" /><path d="M9 12h6" /></>,
    earnings: <><path d="M12 2v20" /><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7H14a3.5 3.5 0 0 1 0 7H6" /></>,
    logout: <><path d="M10 17l5-5-5-5" /><path d="M15 12H3" /><path d="M12 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6" /></>
  };
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {paths[name]}
    </svg>
  );
};

const formatMoney = (value) => `₹${Number(value || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
const approvalLabel = (status) => ({
  PENDING: 'Pending Approval',
  APPROVED: 'Approved',
  REJECTED: 'Rejected'
}[status] || status || 'Pending Approval');

const SellerDashboard = () => {
  const [seller, setSeller] = useState(null);
  const [activeTab, setActiveTab] = useState('overview');
  const [stats, setStats] = useState(null);
  const [products, setProducts] = useState([]);
  const [orders, setOrders] = useState([]);
  const [profile, setProfile] = useState(null);
  const [earnings, setEarnings] = useState(null);
  const [productForm, setProductForm] = useState(emptyProduct);
  const [editingProductId, setEditingProductId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);
  const navigate = useNavigate();

  const loadDashboard = useCallback(async () => {
    const data = await apiRequest('/seller/dashboard');
    setStats(data);
  }, []);

  useEffect(() => {
    let mounted = true;
    const verifySession = async () => {
      try {
        const response = await fetch(`${API}/auth/seller/session`, { credentials: 'include' });
        const data = await response.json().catch(() => ({}));
        if (response.status === 401) {
          navigate('/seller-login/password', { replace: true });
          return;
        }
        if (!response.ok) throw new Error(data.message || 'Unable to verify your Seller session.');
        if (!mounted) return;
        setSeller(data);
        const dashboard = await apiRequest('/seller/dashboard');
        if (mounted) setStats(dashboard);
      } catch (requestError) {
        if (mounted) setError(requestError.message || 'Unable to load Seller Dashboard.');
      } finally {
        if (mounted) setIsLoading(false);
      }
    };
    verifySession();
    return () => { mounted = false; };
  }, [navigate]);

  useEffect(() => {
    if (!seller) return;
    let mounted = true;
    const loadActiveSection = async () => {
      setError('');
      setSuccess('');
      try {
        if (activeTab === 'overview') {
          await loadDashboard();
        } else if (activeTab === 'profile') {
          const data = await apiRequest('/seller/profile');
          if (mounted) setProfile(data);
        } else if (activeTab === 'products') {
          const data = await apiRequest('/seller/products');
          if (mounted) setProducts(data);
        } else if (activeTab === 'orders') {
          const data = await apiRequest('/seller/orders');
          if (mounted) setOrders(data);
        } else if (activeTab === 'earnings') {
          const data = await apiRequest('/seller/earnings');
          if (mounted) setEarnings(data);
        }
      } catch (requestError) {
        if (mounted) setError(requestError.message || 'Unable to load this section.');
      }
    };
    loadActiveSection();
    return () => { mounted = false; };
  }, [activeTab, seller, loadDashboard]);

  const handleLogout = async () => {
    setIsLoggingOut(true);
    setError('');
    try {
      await apiRequest('/auth/seller/logout', { method: 'POST' });
      sessionStorage.setItem('manemade_tab_account', JSON.stringify({ role: 'ANONYMOUS' }));
      window.dispatchEvent(new Event('manemade-auth-change'));
      navigate('/seller-login/password', { replace: true });
    } catch (requestError) {
      setError(requestError.message || 'Unable to log out. Please try again.');
      setIsLoggingOut(false);
    }
  };

  const openNewProductForm = () => {
    setProductForm(emptyProduct);
    setEditingProductId(null);
    setActiveTab('add-product');
  };

  const editProduct = (product) => {
    setProductForm({
      name: product.name || '',
      image: product.image || '',
      category: product.category || '',
      description: product.description || '',
      price: product.price ?? '',
      weight: product.weight || '',
      stockQuantity: product.stockQuantity ?? 0
    });
    setEditingProductId(product.id);
    setActiveTab('add-product');
  };

  const submitProduct = async (event) => {
    event.preventDefault();
    setIsSaving(true);
    setError('');
    setSuccess('');
    const stockQuantity = Number(productForm.stockQuantity);
    const payload = {
      ...productForm,
      price: Number(productForm.price),
      stockQuantity,
      stockStatus: stockQuantity === 0 ? 'Out of Stock' : stockQuantity <= 5 ? 'Low Stock' : 'In Stock'
    };
    try {
      await apiRequest(
        editingProductId ? `/seller/products/${editingProductId}` : '/seller/products',
        {
          method: editingProductId ? 'PUT' : 'POST',
          body: JSON.stringify(payload)
        }
      );
      setSuccess(editingProductId
        ? 'Product updated and sent for Admin reapproval.'
        : 'Product submitted. It will appear publicly after Admin approval.');
      setProductForm(emptyProduct);
      setEditingProductId(null);
      setActiveTab('products');
      const dashboard = await apiRequest('/seller/dashboard');
      setStats(dashboard);
    } catch (requestError) {
      setError(requestError.message || 'Unable to save product.');
    } finally {
      setIsSaving(false);
    }
  };

  const deleteProduct = async (product) => {
    if (!window.confirm(`Delete "${product.name}" from your products?`)) return;
    setError('');
    setSuccess('');
    try {
      await apiRequest(`/seller/products/${product.id}`, { method: 'DELETE' });
      setProducts((current) => current.filter((item) => item.id !== product.id));
      setSuccess('Product removed from your active product list.');
      const dashboard = await apiRequest('/seller/dashboard');
      setStats(dashboard);
    } catch (requestError) {
      setError(requestError.message || 'Unable to delete product.');
    }
  };

  const saveProfile = async (event) => {
    event.preventDefault();
    setIsSaving(true);
    setError('');
    setSuccess('');
    try {
      const updatedProfile = await apiRequest('/seller/profile', {
        method: 'PUT',
        body: JSON.stringify({
          sellerName: profile.sellerName,
          shopName: profile.shopName,
          mobileNumber: profile.mobileNumber,
          shopAddress: profile.shopAddress,
          shopCategory: profile.shopCategory
        })
      });
      setProfile(updatedProfile);
      setSeller((current) => ({ ...current, sellerName: updatedProfile.sellerName, shopName: updatedProfile.shopName }));
      setSuccess('Shop profile updated.');
    } catch (requestError) {
      setError(requestError.message || 'Unable to update shop profile.');
    } finally {
      setIsSaving(false);
    }
  };

  const updateOrderStatus = async (orderLine, status) => {
    setError('');
    try {
      const updatedLine = await apiRequest(`/seller/orders/${orderLine.itemId}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status })
      });
      setOrders((current) => current.map((item) => item.itemId === orderLine.itemId ? updatedLine : item));
      const dashboard = await apiRequest('/seller/dashboard');
      setStats(dashboard);
    } catch (requestError) {
      setError(requestError.message || 'Unable to update order status.');
    }
  };

  const renderOverview = () => (
    <>
      <div className="seller-dashboard-welcome">
        <div>
          <span className="seller-eyebrow">SHOP PERFORMANCE</span>
          <h2>Welcome back, {seller?.sellerName || 'Seller'}</h2>
          <p>Here is what is happening with {seller?.shopName || 'your shop'} today.</p>
        </div>
        <button className="seller-primary-button" onClick={openNewProductForm}>+ Add New Product</button>
      </div>
      <div className="seller-stat-grid">
        {[
          { label: 'Total Products', value: stats?.totalProducts ?? 0, icon: 'products', color: 'orange' },
          { label: 'Total Orders', value: stats?.totalOrders ?? 0, icon: 'orders', color: 'blue' },
          { label: 'Pending Orders', value: stats?.pendingOrders ?? 0, icon: 'overview', color: 'purple' },
          { label: 'Total Sales', value: formatMoney(stats?.totalSales), icon: 'earnings', color: 'green' }
        ].map((item) => (
          <article className="seller-stat-card" key={item.label}>
            <span className={`seller-stat-icon ${item.color}`}><Icon name={item.icon} /></span>
            <div><span>{item.label}</span><strong>{item.value}</strong></div>
          </article>
        ))}
      </div>
      <section className="seller-panel seller-overview-note">
        <div><h3>Grow your shop</h3><p>New products are reviewed by Admin before they appear on the ManeMade storefront.</p></div>
        <button className="seller-outline-button" onClick={() => setActiveTab('products')}>View My Products</button>
      </section>
    </>
  );

  const renderProfile = () => (
    <section className="seller-panel">
      <div className="seller-panel-heading"><div><h2>My Shop Profile</h2><p>Keep your seller and shop details up to date.</p></div></div>
      {profile ? (
        <form className="seller-form-grid" onSubmit={saveProfile}>
          <label>Seller Name<input required maxLength="150" value={profile.sellerName || ''} onChange={(event) => setProfile({ ...profile, sellerName: event.target.value })} /></label>
          <label>Shop Name<input required maxLength="150" value={profile.shopName || ''} onChange={(event) => setProfile({ ...profile, shopName: event.target.value })} /></label>
          <label>Email Address<input type="email" value={profile.email || ''} readOnly /></label>
          <label>Mobile Number<input required maxLength="30" value={profile.mobileNumber || ''} onChange={(event) => setProfile({ ...profile, mobileNumber: event.target.value })} /></label>
          <label>Shop Category<input required maxLength="100" value={profile.shopCategory || ''} onChange={(event) => setProfile({ ...profile, shopCategory: event.target.value })} /></label>
          <label className="seller-form-full">Shop Address<textarea required rows="4" maxLength="5000" value={profile.shopAddress || ''} onChange={(event) => setProfile({ ...profile, shopAddress: event.target.value })} /></label>
          <div className="seller-form-full seller-form-actions"><button className="seller-primary-button" disabled={isSaving}>{isSaving ? 'Saving...' : 'Save Profile'}</button></div>
        </form>
      ) : <p className="seller-empty-state">Loading shop profile…</p>}
    </section>
  );

  const renderProductForm = () => (
    <section className="seller-panel">
      <div className="seller-panel-heading"><div><h2>{editingProductId ? 'Edit Product' : 'Add New Product'}</h2><p>Submitted products remain hidden until Admin approval.</p></div></div>
      <form className="seller-form-grid" onSubmit={submitProduct}>
        <label className="seller-form-full">Product Name<input required maxLength="150" value={productForm.name} onChange={(event) => setProductForm({ ...productForm, name: event.target.value })} /></label>
        <label>Product Image URL<input required type="text" maxLength="2048" placeholder="https://example.com/product.jpg or /Items/product.jpg" value={productForm.image} onChange={(event) => setProductForm({ ...productForm, image: event.target.value })} /></label>
        <label>Category<input required maxLength="100" value={productForm.category} onChange={(event) => setProductForm({ ...productForm, category: event.target.value })} /></label>
        <label>Price (₹)<input required type="number" min="0.01" step="0.01" value={productForm.price} onChange={(event) => setProductForm({ ...productForm, price: event.target.value })} /></label>
        <label>Weight / Quantity<input required maxLength="100" placeholder="e.g. 500 g" value={productForm.weight} onChange={(event) => setProductForm({ ...productForm, weight: event.target.value })} /></label>
        <label>Stock Quantity<input required type="number" min="0" step="1" value={productForm.stockQuantity} onChange={(event) => setProductForm({ ...productForm, stockQuantity: event.target.value })} /></label>
        <label className="seller-form-full">Description<textarea required rows="5" maxLength="5000" value={productForm.description} onChange={(event) => setProductForm({ ...productForm, description: event.target.value })} /></label>
        {productForm.image && <img className="seller-product-preview" src={productForm.image} alt="Product preview" />}
        <div className="seller-form-full seller-form-actions">
          <button type="button" className="seller-outline-button" onClick={() => { setEditingProductId(null); setProductForm(emptyProduct); setActiveTab('products'); }}>Cancel</button>
          <button className="seller-primary-button" disabled={isSaving}>{isSaving ? 'Saving...' : editingProductId ? 'Save Changes' : 'Submit for Approval'}</button>
        </div>
      </form>
    </section>
  );

  const renderProducts = () => (
    <section className="seller-panel seller-table-panel">
      <div className="seller-panel-heading">
        <div><h2>My Products</h2><p>Manage your listings and check Admin approval status.</p></div>
        <button className="seller-primary-button" onClick={openNewProductForm}>+ Add New Product</button>
      </div>
      {products.length ? (
        <div className="seller-table-scroll">
          <table className="seller-table">
            <thead><tr><th>Product</th><th>Name & Details</th><th>Price</th><th>Stock</th><th>Approval</th><th>Actions</th></tr></thead>
            <tbody>{products.map((product) => (
              <tr key={product.id}>
                <td><div className="seller-product-cell"><img src={product.image || '/Items/placeholder.png'} alt={product.name} /><span>#{product.id}</span></div></td>
                <td><strong>{product.name}</strong><small>{product.category} · {product.weight}</small><small>{product.description}</small></td>
                <td className="seller-price">{formatMoney(product.price)}</td>
                <td><span className={`seller-stock-badge ${String(product.stockStatus || '').toLowerCase().replaceAll(' ', '-')}`}>{product.stockStatus}</span><small>{product.stockQuantity} available</small></td>
                <td>
                  <span className={`seller-approval-badge ${String(product.approvalStatus || '').toLowerCase()}`}>{approvalLabel(product.approvalStatus)}</span>
                  {product.approvalStatus === 'APPROVED' && !product.active && <small>Inactive</small>}
                  {product.rejectionReason && <small className="seller-rejection-reason">Reason: {product.rejectionReason}</small>}
                </td>
                <td><div className="seller-row-actions">
                  <button type="button" className="seller-icon-button" aria-label={`Edit ${product.name}`} title="Edit product" onClick={() => editProduct(product)}>Edit</button>
                  <button type="button" className="seller-icon-button delete" aria-label={`Delete ${product.name}`} title="Delete product" onClick={() => deleteProduct(product)}>Delete</button>
                </div></td>
              </tr>
            ))}</tbody>
          </table>
        </div>
      ) : <div className="seller-empty-state">You have not added any products yet.</div>}
    </section>
  );

  const renderOrders = () => (
    <section className="seller-panel seller-table-panel">
      <div className="seller-panel-heading"><div><h2>Manage Orders</h2><p>Orders below include only products from your shop.</p></div></div>
      {orders.length ? (
        <div className="seller-table-scroll">
          <table className="seller-table seller-orders-table">
            <thead><tr><th>Order</th><th>Customer</th><th>Product</th><th>Qty</th><th>Amount</th><th>Status</th><th>Update</th></tr></thead>
            <tbody>{orders.map((order) => {
              const nextStatus = order.status === 'Processing' ? 'Shipped' : order.status === 'Shipped' ? 'Delivered' : '';
              return <tr key={order.itemId}>
                <td>#{order.orderId}<small>{order.createdAt ? new Date(order.createdAt).toLocaleDateString() : ''}</small></td>
                <td><strong>{order.customerName}</strong><small>{order.customerEmail}</small><small>{order.customerPhone}</small><small>{order.deliveryAddress}</small></td>
                <td>{order.productName}<small>Product #{order.productId}</small></td>
                <td>{order.quantity}</td>
                <td className="seller-price">{formatMoney(order.amount)}</td>
                <td><span className={`seller-order-status ${String(order.status).toLowerCase()}`}>{order.status}</span></td>
                <td>{nextStatus
                  ? <button className="seller-outline-button seller-status-action" onClick={() => updateOrderStatus(order, nextStatus)}>Mark {nextStatus}</button>
                  : <span className="seller-muted">—</span>}</td>
              </tr>;
            })}</tbody>
          </table>
        </div>
      ) : <div className="seller-empty-state">No orders for your products yet.</div>}
    </section>
  );

  const renderEarnings = () => (
    <section className="seller-panel seller-table-panel">
      <div className="seller-panel-heading"><div><h2>My Earnings</h2><p>Gross value of delivered, non-cancelled orders.</p></div></div>
      <div className="seller-earnings-total"><span>Total Earnings</span><strong>{formatMoney(earnings?.totalEarnings)}</strong></div>
      <h3 className="seller-subheading">Completed sales</h3>
      {earnings?.transactions?.length ? (
        <div className="seller-table-scroll">
          <table className="seller-table">
            <thead><tr><th>Order</th><th>Product</th><th>Quantity</th><th>Delivered Amount</th><th>Date</th></tr></thead>
            <tbody>{earnings.transactions.map((line) => (
              <tr key={line.itemId}><td>#{line.orderId}</td><td>{line.productName}</td><td>{line.quantity}</td><td className="seller-price">{formatMoney(line.amount)}</td><td>{line.createdAt ? new Date(line.createdAt).toLocaleDateString() : '—'}</td></tr>
            ))}</tbody>
          </table>
        </div>
      ) : <div className="seller-empty-state">Delivered sales will appear here.</div>}
    </section>
  );

  const titles = {
    overview: 'Dashboard Overview',
    profile: 'My Shop Profile',
    'add-product': editingProductId ? 'Edit Product' : 'Add New Product',
    products: 'My Products',
    orders: 'Manage Orders',
    earnings: 'My Earnings'
  };

  if (isLoading) {
    return <main className="seller-dashboard-loading">Verifying your Seller account…</main>;
  }

  return (
    <main className="seller-dashboard">
      <aside className="seller-sidebar">
        <div className="seller-brand"><span className="seller-brand-mark">M</span><div><strong>ManeMade</strong><small>Seller Center</small></div></div>
        <div className="seller-shop-summary"><span className="seller-shop-avatar">{(seller?.shopName || 'S').slice(0, 1).toUpperCase()}</span><div><strong>{seller?.shopName || 'My Shop'}</strong><small>{seller?.email}</small></div></div>
        <nav className="seller-nav" aria-label="Seller dashboard">
          <span className="seller-nav-label">SHOP MANAGEMENT</span>
          {navItems.map((item) => (
            <button type="button" key={item.id} className={`seller-nav-item ${activeTab === item.id ? 'active' : ''}`} onClick={() => setActiveTab(item.id)}>
              <Icon name={item.icon} /><span>{item.label}</span>
            </button>
          ))}
        </nav>
        <div className="seller-sidebar-footer">
          <button type="button" className="seller-nav-item seller-logout" onClick={handleLogout} disabled={isLoggingOut}>
            <Icon name="logout" /><span>{isLoggingOut ? 'Signing out…' : 'Logout'}</span>
          </button>
        </div>
      </aside>
      <section className="seller-dashboard-main">
        <header className="seller-topbar"><div><span className="seller-eyebrow">SELLER CENTER</span><h1>{titles[activeTab]}</h1></div><div className="seller-topbar-profile"><span>{seller?.sellerName}</span><small>{seller?.email}</small></div></header>
        <div className="seller-dashboard-content">
          {error && <div className="seller-alert error" role="alert">{error}</div>}
          {success && <div className="seller-alert success" role="status">{success}</div>}
          {activeTab === 'overview' && renderOverview()}
          {activeTab === 'profile' && renderProfile()}
          {activeTab === 'add-product' && renderProductForm()}
          {activeTab === 'products' && renderProducts()}
          {activeTab === 'orders' && renderOrders()}
          {activeTab === 'earnings' && renderEarnings()}
        </div>
      </section>
    </main>
  );
};

export default SellerDashboard;
