import React, { useState, useEffect } from 'react';
import '../styles/admin.css';
import AdminLogin from './AdminLogin';

const Admin = () => {
  const [activeTab, setActiveTab] = useState('orders');
  const [users, setUsers] = useState([]);
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(false);
  const [showEditor, setShowEditor] = useState(false);
  const [currentProduct, setCurrentProduct] = useState(null);
  const [productForm, setProductForm] = useState({
    name: '',
    price: '',
    weight: '',
    stockStatus: 'In Stock',
    image: '',
    updates: ''
  });
  const [orders, setOrders] = useState([]);
  const [sellerApplications, setSellerApplications] = useState([]);
  const [approvedSellers, setApprovedSellers] = useState([]);
  const [approvedSellersNeedingPasswordSetup, setApprovedSellersNeedingPasswordSetup] = useState([]);
  const [sellerPasswordForms, setSellerPasswordForms] = useState({});
  const [productError, setProductError] = useState('');
  const [applicationError, setApplicationError] = useState('');
  const [sellerListError, setSellerListError] = useState('');
  const [applicationActionId, setApplicationActionId] = useState(null);
  const [passwordSetupActionId, setPasswordSetupActionId] = useState(null);
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const [isCheckingAuth, setIsCheckingAuth] = useState(true);

  const handleLogout = async () => {
    try {
      await fetch('http://localhost:8080/api/admin/logout', {
        method: 'POST',
        credentials: 'include'
      });
    } catch (error) {
      console.error('Error ending Admin session:', error);
    }
    setIsAuthenticated(false);
    window.dispatchEvent(new Event('manemade-auth-change'));
  };

  useEffect(() => {
    fetch('http://localhost:8080/api/admin/session', { credentials: 'include' })
      .then((response) => setIsAuthenticated(response.ok))
      .catch(() => setIsAuthenticated(false))
      .finally(() => setIsCheckingAuth(false));
  }, []);

  // Fetch products from backend
  const fetchProducts = async () => {
    setLoading(true);
    setProductError('');
    try {
      const response = await fetch('http://localhost:8080/api/admin/products', { credentials: 'include' });
      const data = await response.json();
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error(data.message || 'Unable to load inventory.');
      }
      setProducts(data);
    } catch (error) {
      setProductError(error.message || 'Unable to load inventory.');
    } finally {
      setLoading(false);
    }
  };

  // Fetch users from backend
  const fetchUsers = async () => {
    setLoading(true);
    try {
      const response = await fetch('http://localhost:8080/api/users');
      const data = await response.json();
      setUsers(data);
    } catch (error) {
      console.error('Error fetching users:', error);
    } finally {
      setLoading(false);
    }
  };

  // Fetch orders from backend
  const fetchOrders = async () => {
    setLoading(true);
    try {
      const response = await fetch('http://localhost:8080/api/orders', { credentials: 'include' });
      const data = await response.json();
      setOrders(data);
    } catch (error) {
      console.error('Error fetching orders:', error);
    } finally {
      setLoading(false);
    }
  };

  const fetchSellerApplications = async () => {
    setLoading(true);
    setApplicationError('');
    try {
      const response = await fetch('http://localhost:8080/api/admin/seller-applications', {
        credentials: 'include'
      });
      const applications = await response.json().catch(() => ({}));
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error(applications.message || `Unable to load seller applications (HTTP ${response.status}).`);
      }
      setSellerApplications(applications);
    } catch (error) {
      setApplicationError(error.message || 'Unable to load seller applications.');
    } finally {
      setLoading(false);
    }
  };

  const fetchApprovedSellers = async () => {
    setLoading(true);
    setSellerListError('');
    try {
      const [sellersResponse, passwordSetupResponse] = await Promise.all([
        fetch('http://localhost:8080/api/admin/sellers', { credentials: 'include' }),
        fetch('http://localhost:8080/api/admin/seller-applications/password-setup', { credentials: 'include' })
      ]);
      const [sellers, sellersNeedingPasswordSetup] = await Promise.all([
        sellersResponse.json().catch(() => ({})),
        passwordSetupResponse.json().catch(() => ({}))
      ]);
      if (sellersResponse.status === 401 || passwordSetupResponse.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!sellersResponse.ok) {
        throw new Error(
          sellers.message || `Unable to load approved sellers (HTTP ${sellersResponse.status}). Restart the backend and try again.`
        );
      }
      if (!passwordSetupResponse.ok) {
        throw new Error(
          sellersNeedingPasswordSetup.message
            || `Unable to load approved seller accounts (HTTP ${passwordSetupResponse.status}). Restart the backend and try again.`
        );
      }
      setApprovedSellers(sellers);
      setApprovedSellersNeedingPasswordSetup(sellersNeedingPasswordSetup);
    } catch (error) {
      setSellerListError(error.message || 'Unable to load approved sellers.');
    } finally {
      setLoading(false);
    }
  };

  const updateSellerPasswordForm = (applicationId, field, value) => {
    setSellerPasswordForms((current) => ({
      ...current,
      [applicationId]: {
        ...(current[applicationId] || { password: '', confirmPassword: '' }),
        [field]: value
      }
    }));
  };

  const initializeSellerPassword = async (event, applicationId) => {
    event.preventDefault();
    const form = sellerPasswordForms[applicationId] || { password: '', confirmPassword: '' };
    if (form.password !== form.confirmPassword) {
      setSellerListError('Password and confirmation do not match.');
      return;
    }

    setPasswordSetupActionId(applicationId);
    setSellerListError('');
    try {
      const response = await fetch(
        `http://localhost:8080/api/admin/seller-applications/${applicationId}/initialize-password`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          credentials: 'include',
          body: JSON.stringify(form)
        }
      );
      const data = await response.json();
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error(data.message || 'Unable to initialize seller password.');
      }
      setSellerPasswordForms((current) => {
        const next = { ...current };
        delete next[applicationId];
        return next;
      });
      await fetchApprovedSellers();
    } catch (error) {
      setSellerListError(error.message || 'Unable to initialize seller password.');
    } finally {
      setPasswordSetupActionId(null);
    }
  };

  const reviewSellerApplication = async (applicationId, action) => {
    setApplicationActionId(applicationId);
    setApplicationError('');
    try {
      const response = await fetch(`http://localhost:8080/api/admin/seller-applications/${applicationId}/${action}`, {
        method: 'POST',
        credentials: 'include'
      });
      const data = await response.json();
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error(data.message || `Unable to ${action} this seller application.`);
      }
      await Promise.all([fetchSellerApplications(), fetchApprovedSellers()]);
    } catch (error) {
      setApplicationError(error.message || `Unable to ${action} this seller application.`);
    } finally {
      setApplicationActionId(null);
    }
  };

  React.useEffect(() => {
    if (!isAuthenticated) return;
    
    if (activeTab === 'users') {
      fetchUsers();
    } else if (activeTab === 'products' || activeTab === 'seller-products') {
      fetchProducts();
    } else if (activeTab === 'orders') {
      fetchOrders();
    } else if (activeTab === 'seller-applications') {
      fetchSellerApplications();
    } else if (activeTab === 'sellers') {
      fetchApprovedSellers();
    }
  }, [activeTab, isAuthenticated]);

  const handleDeleteUser = async (id) => {
    if (window.confirm('Are you sure you want to delete this user?')) {
      try {
        const response = await fetch(`http://localhost:8080/api/users/${id}`, {
          method: 'DELETE',
        });
        if (response.ok) {
          setUsers(users.filter(u => u.id !== id));
        }
      } catch (error) {
        console.error('Error deleting user:', error);
      }
    }
  };

  const handleDeleteProduct = async (product) => {
    const description = product.sellerName ? `seller product "${product.name}"` : `"${product.name}"`;
    if (!window.confirm(`Remove ${description} from inventory?`)) return;
    try {
      const response = await fetch(`http://localhost:8080/api/admin/products/${product.id}`, {
        method: 'DELETE',
        credentials: 'include'
      });
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error('Unable to remove this product.');
      }
      setProducts((current) => current.filter((item) => item.id !== product.id));
    } catch (error) {
      setProductError(error.message || 'Unable to remove this product.');
    }
  };

  const handleSaveProduct = async (e) => {
    e.preventDefault();
    const isEdit = !!currentProduct;
    const url = isEdit 
      ? `http://localhost:8080/api/admin/products/${currentProduct.id}`
      : 'http://localhost:8080/api/admin/products';
    
    try {
      const response = await fetch(url, {
        method: isEdit ? 'PUT' : 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify(productForm)
      });
      
      if (response.ok) {
        fetchProducts();
        setShowEditor(false);
        setProductForm({ name: '', price: '', weight: '', stockStatus: 'In Stock', image: '', updates: '' });
      } else {
        const data = await response.json().catch(() => ({}));
        setProductError(data.message || 'Unable to save product.');
      }
    } catch (error) {
      setProductError(error.message || 'Unable to save product.');
    }
  };

  const reviewSellerProduct = async (product, status) => {
    const rejectionReason = status === 'REJECTED'
      ? window.prompt('Optional rejection reason for the seller:', '')
      : null;
    if (status === 'REJECTED' && rejectionReason === null) return;

    try {
      const response = await fetch(`http://localhost:8080/api/admin/products/${product.id}/review`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ status, rejectionReason })
      });
      const data = await response.json().catch(() => ({}));
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error(data.message || 'Unable to review this product.');
      }
      await fetchProducts();
    } catch (error) {
      setProductError(error.message || 'Unable to review this product.');
    }
  };

  const toggleProductAvailability = async (product) => {
    try {
      const response = await fetch(`http://localhost:8080/api/admin/products/${product.id}/availability`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ active: !product.active })
      });
      const data = await response.json().catch(() => ({}));
      if (response.status === 401) {
        setIsAuthenticated(false);
        throw new Error('Your Admin session has expired. Please sign in again.');
      }
      if (!response.ok) {
        throw new Error(data.message || 'Unable to update product availability.');
      }
      await fetchProducts();
    } catch (error) {
      setProductError(error.message || 'Unable to update product availability.');
    }
  };

  const openEditor = (product = null) => {
    if (product) {
      setCurrentProduct(product);
      setProductForm({
        name: product.name,
        price: product.price,
        weight: product.weight || '',
        stockStatus: product.stockStatus || 'In Stock',
        image: product.image || '',
        updates: product.updates || ''
      });
    } else {
      setCurrentProduct(null);
      setProductForm({ name: '', price: '', weight: '', stockStatus: 'In Stock', image: '', updates: '' });
    }
    setShowEditor(true);
  };

  const handleUpdateOrderStatus = async (orderId, newStatus) => {
    try {
      const response = await fetch(`http://localhost:8080/api/orders/${orderId}/status`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ status: newStatus })
      });
      if (response.ok) {
        fetchOrders(); // Refresh orders
      }
    } catch (error) {
      console.error('Error updating status:', error);
    }
  };

  const handleDeleteOrder = async (orderId) => {
    if (window.confirm('Permanent delete this order?')) {
      try {
        const response = await fetch(`http://localhost:8080/api/orders/${orderId}`, {
          method: 'DELETE',
          credentials: 'include'
        });
        if (response.ok) {
          setOrders(orders.filter(o => o.id !== orderId));
        }
      } catch (error) {
        console.error('Error deleting order:', error);
      }
    }
  };

  const renderOrders = () => (
    <div className="admin-view fade-in">
      <div className="section-header">
        <h2>Order Management</h2>
        <span className="count-badge">{orders.length} Total</span>
      </div>
      <table className="admin-table orders-table">
        <thead>
          <tr>
            <th>Order ID</th>
            <th>Customer</th>
            <th>Delivery Address</th>
            <th>Amount</th>
            <th>Status</th>
            <th>Delete</th>
          </tr>
        </thead>
        <tbody>
          {loading ? (
            <tr><td colSpan="6">Loading orders...</td></tr>
          ) : orders.length === 0 ? (
            <tr><td colSpan="6" style={{textAlign: 'center', padding: '2rem'}}>No orders found in database</td></tr>
          ) : orders.map((order) => (
            <tr key={order.id}>
              <td>
                <div className="cell-stacked">
                  <span className="cell-main">#{order.id}</span>
                  <span className="cell-sub">{new Date(order.createdAt).toLocaleDateString()}</span>
                </div>
              </td>
              <td>
                <div className="cell-stacked">
                  <span className="cell-main">{order.fullName}</span>
                  <span className="cell-sub">Ph: {order.phone}</span>
                </div>
              </td>
              <td>
                <div className="cell-stacked">
                  <span className="cell-main" title={order.address}>{order.address.substring(0, 30)}...</span>
                  <span className="cell-sub">{order.city} - {order.pincode}</span>
                </div>
              </td>
              <td>
                <div className="cell-stacked">
                  <span className="cell-main">₹{order.totalAmount}</span>
                  <span className="cell-sub">{order.paymentMethod === 'cod' ? 'Cash on Delivery' : order.paymentMethod.toUpperCase()}</span>
                </div>
              </td>
              <td>
                <select 
                  className={`status-select ${order.status.toLowerCase()}`}
                  value={order.status}
                  onChange={(e) => handleUpdateOrderStatus(order.id, e.target.value)}
                >
                  <option value="Processing">Processing</option>
                  <option value="Shipping">Shipping</option>
                  <option value="Delivered">Delivered</option>
                  <option value="Cancelled">Cancelled</option>
                </select>
              </td>
              <td>
                <button 
                  className="icon-btn delete" 
                  title="Delete Order"
                  onClick={() => handleDeleteOrder(order.id)}
                >
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="3 6 5 6 21 6"></polyline><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path><line x1="10" y1="11" x2="10" y2="17"></line><line x1="14" y1="11" x2="14" y2="17"></line></svg>
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );

  const renderProducts = () => (
    <div className="admin-view fade-in">
      <div className="section-header centered">
        <h2>Inventory Management</h2>
        <span className="count-badge">{products.length} Items</span>
      </div>
      {productError && <p className="admin-inline-error" role="alert">{productError}</p>}
      <table className="admin-table products-table">
        <thead>
          <tr>
            <th>Product</th>
            <th>Name</th>
            <th>Price</th>
            <th>Stock Status</th>
            <th>Action</th>
          </tr>
        </thead>
        <tbody>
          {loading ? (
            <tr><td colSpan="5">Loading inventory...</td></tr>
          ) : products.length === 0 ? (
            <tr><td colSpan="5">No products are currently in inventory.</td></tr>
          ) : products.map((p) => (
            <tr key={p.id}>
              <td className="product-img-cell">
                <div className="cell-stacked-horizontal">
                  <img src={p.image || 'https://via.placeholder.com/50'} alt={p.name} className="admin-thumbnail" />
                  <span className="cell-sub">#{p.id}</span>
                </div>
              </td>
              <td>
                <div className="cell-stacked">
                  <span className="cell-main p-name">{p.name}</span>
                  <span className="cell-sub p-weight">{p.weight}</span>
                  {p.category && <span className="cell-sub">{p.category}</span>}
                  {p.sellerName && (
                    <span className="cell-sub">Seller: {p.sellerName} · Shop: {p.shopName}</span>
                  )}
                  {p.description && <span className="cell-sub">{p.description}</span>}
                </div>
              </td>
              <td>
                <div className="cell-stacked">
                  <span className="cell-main p-price">₹{p.price}</span>
                  <span className="cell-sub">per pack</span>
                </div>
              </td>
              <td>
                <div className="cell-stacked">
                  <span className={`status-badge ${p.stockStatus === 'Out of Stock' ? 'out' : 'good'}`}>
                    {p.stockStatus}
                  </span>
                  {p.sellerName && (
                    <span className="cell-sub">Quantity: {p.stockQuantity}</span>
                  )}
                  <span className={`product-approval-badge ${String(p.approvalStatus || 'APPROVED').toLowerCase()}`}>
                    {String(p.approvalStatus || 'APPROVED').replace('_', ' ')}
                  </span>
                  {p.rejectionReason && <span className="cell-sub">Reason: {p.rejectionReason}</span>}
                  <span className="cell-sub">{p.active ? 'Active' : 'Inactive'} · {p.updates || 'No recent updates'}</span>
                </div>
              </td>
              <td>
                <div className="cell-actions">
                  <button className="icon-btn edit" title="Update Product" onClick={() => openEditor(p)}>
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"></path><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"></path></svg>
                  </button>
                  <button className="icon-btn delete" title="Remove Product" onClick={() => handleDeleteProduct(p)}>
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="3 6 5 6 21 6"></polyline><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path><line x1="10" y1="11" x2="10" y2="17"></line><line x1="14" y1="11" x2="14" y2="17"></line></svg>
                  </button>
                  {p.sellerName && p.approvalStatus === 'PENDING' && (
                    <>
                      <button type="button" className="product-review-btn approve" onClick={() => reviewSellerProduct(p, 'APPROVED')}>
                        Approve
                      </button>
                      <button type="button" className="product-review-btn reject" onClick={() => reviewSellerProduct(p, 'REJECTED')}>
                        Reject
                      </button>
                    </>
                  )}
                  <button
                    type="button"
                    className="product-review-btn availability"
                    disabled={!p.active && p.approvalStatus !== 'APPROVED'}
                    onClick={() => toggleProductAvailability(p)}
                  >
                    {p.active ? 'Deactivate' : 'Activate'}
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <div className="section-footer">
         <button className="primary-btn sm" onClick={() => openEditor()}>+ Add New Product</button>
      </div>

      {showEditor && (
        <div className="modal-overlay">
          <div className="modal-content admin-modal">
            <h3>{currentProduct ? 'Edit Product' : 'Add New Product'}</h3>
            <form onSubmit={handleSaveProduct}>
              <div className="form-group">
                <label>Product Name</label>
                <input 
                  type="text" 
                  value={productForm.name} 
                  onChange={(e) => setProductForm({...productForm, name: e.target.value})}
                  required 
                />
              </div>
              <div className="form-row">
                <div className="form-group">
                  <label>Price (₹)</label>
                  <input 
                    type="number" 
                    value={productForm.price} 
                    onChange={(e) => setProductForm({...productForm, price: e.target.value})}
                    required 
                  />
                </div>
                <div className="form-group">
                  <label>Weight (e.g. 500g)</label>
                  <input 
                    type="text" 
                    value={productForm.weight} 
                    onChange={(e) => setProductForm({...productForm, weight: e.target.value})}
                    required 
                  />
                </div>
              </div>
              <div className="form-group">
                <label>Stock Status</label>
                <select 
                  value={productForm.stockStatus} 
                  onChange={(e) => setProductForm({...productForm, stockStatus: e.target.value})}
                >
                  <option value="In Stock">In Stock</option>
                  <option value="Out of Stock">Out of Stock</option>
                  <option value="Low Stock">Low Stock</option>
                </select>
              </div>
              <div className="form-group">
                <label>Image URL (Google Drive/Link)</label>
                <input 
                  type="text" 
                  value={productForm.image} 
                  onChange={(e) => setProductForm({...productForm, image: e.target.value})}
                  placeholder="https://example.com/image.jpg"
                  required 
                />
              </div>
              <div className="form-group">
                <label>Updates/Notes</label>
                <input 
                  type="text" 
                  value={productForm.updates} 
                  onChange={(e) => setProductForm({...productForm, updates: e.target.value})}
                  placeholder="e.g. Freshly packed"
                />
              </div>
              <div className="modal-actions">
                <button type="button" className="secondary-btn" onClick={() => setShowEditor(false)}>Cancel</button>
                <button type="submit" className="primary-btn">Save Product</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );

  const renderSellerProducts = () => {
    const sellerProducts = products.filter((product) => product.sellerName);
    return (
      <div className="admin-view fade-in">
        <div className="section-header">
          <h2>Seller Products</h2>
          <span className="count-badge">{sellerProducts.length} Items</span>
        </div>
        {productError && <p className="admin-inline-error" role="alert">{productError}</p>}
        <div className="admin-table-container">
          <table className="admin-table seller-products-table">
            <thead>
              <tr>
                <th>Product</th>
                <th>Seller / Shop</th>
                <th>Details</th>
                <th>Price / Stock</th>
                <th>Approval</th>
                <th>Admin Action</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr><td colSpan="6">Loading seller products...</td></tr>
              ) : sellerProducts.length === 0 ? (
                <tr><td colSpan="6" className="seller-applications-empty">No seller products have been submitted.</td></tr>
              ) : sellerProducts.map((product) => (
                <tr key={product.id}>
                  <td>
                    <div className="cell-stacked-horizontal">
                      <img src={product.image || 'https://via.placeholder.com/50'} alt={product.name} className="admin-thumbnail" />
                      <div className="cell-stacked">
                        <span className="cell-main">{product.name}</span>
                        <span className="cell-sub">#{product.id}</span>
                      </div>
                    </div>
                  </td>
                  <td>
                    <div className="cell-stacked">
                      <span className="cell-main">{product.sellerName}</span>
                      <span className="cell-sub">{product.shopName}</span>
                    </div>
                  </td>
                  <td>
                    <div className="cell-stacked seller-product-details">
                      <span className="cell-sub">{product.category} · {product.weight}</span>
                      <span className="cell-sub">{product.description}</span>
                    </div>
                  </td>
                  <td>
                    <div className="cell-stacked">
                      <span className="cell-main p-price">₹{product.price}</span>
                      <span className="cell-sub">{product.stockStatus} · {product.stockQuantity} available</span>
                    </div>
                  </td>
                  <td>
                    <div className="cell-stacked">
                      <span className={`product-approval-badge ${String(product.approvalStatus || 'PENDING').toLowerCase()}`}>
                        {String(product.approvalStatus || 'PENDING').replace('_', ' ')}
                      </span>
                      {product.rejectionReason && <span className="cell-sub">Reason: {product.rejectionReason}</span>}
                    </div>
                  </td>
                  <td>
                    <div className="seller-product-admin-actions">
                      <button
                        type="button"
                        className="product-review-btn approve"
                        disabled={product.approvalStatus === 'APPROVED' && product.active}
                        onClick={() => reviewSellerProduct(product, 'APPROVED')}
                      >
                        {product.approvalStatus === 'APPROVED' && product.active ? 'Added' : 'Add to Store'}
                      </button>
                      <button
                        type="button"
                        className="product-review-btn reject"
                        onClick={() => handleDeleteProduct(product)}
                      >
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    );
  };

  const renderUsers = () => (
    <div className="admin-view fade-in">
      <div className="section-header">
        <h2>User Management</h2>
        <span className="count-badge">{users.length} Users</span>
      </div>
      <table className="admin-table users-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>Name</th>
            <th>Email</th>
            <th>Account Date</th>
            <th>Action</th>
          </tr>
        </thead>
        <tbody>
          {loading ? (
            <tr><td colSpan="5">Loading users...</td></tr>
          ) : users.length === 0 ? (
            <tr><td colSpan="5">No users found.</td></tr>
          ) : (
            users.map((user) => (
              <tr key={user.id}>
                <td><span className="cell-sub">#{user.id}</span></td>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">{user.firstName} {user.lastName}</span>
                    <span className="cell-sub">Customer</span>
                  </div>
                </td>
                <td><span className="cell-main">{user.email}</span></td>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">
                      {user.createdAt ? new Date(user.createdAt).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) : 'Join Date Hidden'}
                    </span>
                    <span className="cell-sub">
                      {user.createdAt ? new Date(user.createdAt).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' }) : ''}
                    </span>
                  </div>
                </td>
                <td>
                  <button 
                    className="icon-btn delete" 
                    title="Remove User"
                    onClick={() => handleDeleteUser(user.id)}
                  >
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polyline points="3 6 5 6 21 6"></polyline><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path><line x1="10" y1="11" x2="10" y2="17"></line><line x1="14" y1="11" x2="14" y2="17"></line></svg>
                  </button>
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );

  const renderSellerApplications = () => (
    <div className="admin-view fade-in">
      <div className="section-header">
        <h2>Seller Applications</h2>
        <span className="count-badge">{sellerApplications.length} Pending</span>
      </div>
      {applicationError && <p className="seller-application-error" role="alert">{applicationError}</p>}
      <div className="admin-table-container">
        <table className="admin-table seller-applications-table">
          <thead>
            <tr>
              <th>Seller / Shop</th>
              <th>Contact</th>
              <th>Address / Category</th>
              <th>Submitted</th>
              <th>Review</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan="5">Loading seller applications...</td></tr>
            ) : sellerApplications.length === 0 ? (
              <tr><td colSpan="5" className="seller-applications-empty">No pending seller applications.</td></tr>
            ) : sellerApplications.map((application) => (
              <tr key={application.id}>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">{application.sellerName}</span>
                    <span className="cell-sub">{application.shopName}</span>
                  </div>
                </td>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">{application.email}</span>
                    <span className="cell-sub">{application.mobileNumber}</span>
                  </div>
                </td>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">{application.shopAddress}</span>
                    <span className="cell-sub">{application.shopCategory}</span>
                  </div>
                </td>
                <td>
                  <span className="cell-main">
                    {application.submittedAt
                      ? new Date(application.submittedAt).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' })
                      : '—'}
                  </span>
                </td>
                <td>
                  <div className="seller-review-actions">
                    <button
                      type="button"
                      className="seller-review-btn approve"
                      onClick={() => reviewSellerApplication(application.id, 'approve')}
                      disabled={applicationActionId === application.id}
                    >
                      {applicationActionId === application.id ? 'Working...' : 'Approve'}
                    </button>
                    <button
                      type="button"
                      className="seller-review-btn reject"
                      onClick={() => reviewSellerApplication(application.id, 'reject')}
                      disabled={applicationActionId === application.id}
                    >
                      Reject
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );

  const renderSellers = () => (
    <div className="admin-view fade-in">
      <div className="section-header">
        <h2>Sellers</h2>
        <span className="count-badge">{approvedSellers.length} Approved</span>
      </div>
      {sellerListError && <p className="seller-application-error" role="alert">{sellerListError}</p>}
      <div className="admin-table-container">
        <table className="admin-table approved-sellers-table">
          <thead>
            <tr>
              <th>Seller / Shop</th>
              <th>Contact</th>
              <th>Shop Address</th>
              <th>Category</th>
              <th>Approved</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan="5">Loading approved sellers...</td></tr>
            ) : approvedSellers.length === 0 ? (
              <tr><td colSpan="5" className="seller-applications-empty">No approved sellers yet.</td></tr>
            ) : approvedSellers.map((seller) => (
              <tr key={seller.id}>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">{seller.sellerName}</span>
                    <span className="cell-sub">{seller.shopName}</span>
                  </div>
                </td>
                <td>
                  <div className="cell-stacked">
                    <span className="cell-main">{seller.email}</span>
                    <span className="cell-sub">{seller.mobileNumber}</span>
                  </div>
                </td>
                <td className="seller-approved-address">{seller.shopAddress}</td>
                <td><span className="cell-sub">{seller.shopCategory}</span></td>
                <td>
                  <span className="cell-main">
                    {seller.reviewedAt
                      ? new Date(seller.reviewedAt).toLocaleDateString('en-IN', {
                        day: '2-digit', month: 'short', year: 'numeric'
                      })
                      : '—'}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <section className="seller-password-setup-section" aria-labelledby="seller-password-setup-title">
        <div className="section-header">
          <h3 id="seller-password-setup-title">Approved Sellers Needing Password Setup</h3>
          <span className="count-badge">{approvedSellersNeedingPasswordSetup.length}</span>
        </div>
        {loading ? (
          <p className="seller-applications-empty">Loading password setup requests...</p>
        ) : approvedSellersNeedingPasswordSetup.length === 0 ? (
          <p className="seller-applications-empty">No approved sellers need password setup.</p>
        ) : (
          <div className="seller-password-setup-list">
            {approvedSellersNeedingPasswordSetup.map((application) => {
              const form = sellerPasswordForms[application.id] || { password: '', confirmPassword: '' };
              return (
                <form
                  className="seller-password-setup-card"
                  key={application.id}
                  onSubmit={(event) => initializeSellerPassword(event, application.id)}
                >
                  <div className="cell-stacked">
                    <span className="cell-main">{application.sellerName}</span>
                    <span className="cell-sub">{application.shopName}</span>
                    <span className="cell-sub">{application.email}</span>
                  </div>
                  <div className="seller-password-setup-fields">
                    <label>
                      New Password
                      <input
                        type="password"
                        autoComplete="new-password"
                        value={form.password}
                        onChange={(event) => updateSellerPasswordForm(
                          application.id, 'password', event.target.value
                        )}
                        minLength="8"
                        maxLength="72"
                        required
                      />
                    </label>
                    <label>
                      Confirm Password
                      <input
                        type="password"
                        autoComplete="new-password"
                        value={form.confirmPassword}
                        onChange={(event) => updateSellerPasswordForm(
                          application.id, 'confirmPassword', event.target.value
                        )}
                        minLength="8"
                        maxLength="72"
                        required
                      />
                    </label>
                    <button
                      type="submit"
                      className="seller-review-btn approve"
                      disabled={passwordSetupActionId !== null}
                    >
                      {passwordSetupActionId === application.id ? 'Saving...' : 'Set Password & Activate'}
                    </button>
                  </div>
                </form>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );

  const renderContent = () => {
    switch(activeTab) {
      case 'orders': return renderOrders();
      case 'products': return renderProducts();
      case 'seller-products': return renderSellerProducts();
      case 'users': return renderUsers();
      case 'seller-applications': return renderSellerApplications();
      case 'sellers': return renderSellers();
      default: return renderOrders();
    }
  };

  if (isCheckingAuth) {
    return <div className="admin-login-container">Verifying Admin session...</div>;
  }

  if (!isAuthenticated) {
    return <AdminLogin onLogin={() => setIsAuthenticated(true)} />;
  }

  return (
    <div className="admin-page">
      <aside className="admin-sidebar">
        <div className="admin-logo">
          <h2>Admin Dashboard</h2>
        </div>
        <nav className="admin-nav">
          <button 
            className={`nav-item ${activeTab === 'orders' ? 'active' : ''}`}
            onClick={() => setActiveTab('orders')}
          >
            <span>🛍️</span> Orders
          </button>
          <button 
            className={`nav-item ${activeTab === 'products' ? 'active' : ''}`}
            onClick={() => setActiveTab('products')}
          >
            <span>🧴</span> Products
          </button>
          <button
            className={`nav-item ${activeTab === 'seller-products' ? 'active' : ''}`}
            onClick={() => setActiveTab('seller-products')}
          >
            <span>🛍️</span> Seller Products
          </button>
          <button 
            className={`nav-item ${activeTab === 'users' ? 'active' : ''}`}
            onClick={() => setActiveTab('users')}
          >
            <span>👥</span> Users
          </button>
          <button
            className={`nav-item ${activeTab === 'seller-applications' ? 'active' : ''}`}
            onClick={() => setActiveTab('seller-applications')}
          >
            <span>🏪</span> Seller Applications
          </button>
          <button
            className={`nav-item ${activeTab === 'sellers' ? 'active' : ''}`}
            onClick={() => setActiveTab('sellers')}
          >
            <span>🧑‍🌾</span> Sellers
          </button>
        </nav>
        <div className="sidebar-footer">
          <button className="logout-btn" onClick={handleLogout}>Log Out</button>
        </div>
      </aside>

      <main className="admin-main">
        <div className="admin-content">
          {renderContent()}
        </div>
      </main>
    </div>
  );
};

export default Admin;
