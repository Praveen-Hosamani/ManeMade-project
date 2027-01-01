-- backend/sql/schema.sql

-- Drop tables in order of dependencies
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS seller_applications;
DROP TABLE IF EXISTS users;

-- Products table
CREATE TABLE products (
    id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    price DOUBLE PRECISION NOT NULL,
    stock_status VARCHAR(50) NOT NULL,
    updates VARCHAR(255),
    image VARCHAR(2048),
    weight VARCHAR(50),
    category VARCHAR(100),
    description TEXT,
    stock_quantity INTEGER NOT NULL DEFAULT 0,
    approval_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    rejection_reason TEXT
);

-- Users table
CREATE TABLE users (
    id SERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    otp VARCHAR(10),
    otp_expiry TIMESTAMP,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Seller accounts remain pending until an authenticated Admin approves them.
CREATE TABLE seller_applications (
    id SERIAL PRIMARY KEY,
    seller_name VARCHAR(150) NOT NULL,
    shop_name VARCHAR(150) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    mobile_number VARCHAR(30) NOT NULL,
    shop_address TEXT NOT NULL,
    shop_category VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    active BOOLEAN NOT NULL DEFAULT FALSE,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP
);

ALTER TABLE products
    ADD COLUMN seller_application_id INTEGER REFERENCES seller_applications(id);

-- Orders table
CREATE TABLE orders (
    id SERIAL PRIMARY KEY,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    address TEXT NOT NULL,
    city VARCHAR(100) NOT NULL,
    pincode VARCHAR(20) NOT NULL,
    total_amount DOUBLE PRECISION NOT NULL,
    payment_method VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'Processing',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Order Items table
CREATE TABLE order_items (
    id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id INTEGER NOT NULL REFERENCES products(id),
    quantity INTEGER NOT NULL,
    price DOUBLE PRECISION NOT NULL,
    seller_status VARCHAR(30) NOT NULL DEFAULT 'Processing'
);
