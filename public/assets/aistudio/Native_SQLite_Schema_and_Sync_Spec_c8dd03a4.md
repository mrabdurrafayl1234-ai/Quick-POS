# QuickPOS Native Offline-First SQLite Schema & Universal Sync Spec

## 1. Embedded SQLite Schema (`quickpos.db` — WAL Mode)

```sql
PRAGMA journal_mode = WAL;
PRAGMA foreign_keys = ON;

CREATE TABLE products (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    sku TEXT UNIQUE NOT NULL,
    category TEXT NOT NULL,
    cost_price REAL NOT NULL DEFAULT 0,
    selling_price REAL NOT NULL DEFAULT 0,
    stock_qty REAL NOT NULL DEFAULT 0,
    low_stock_threshold REAL NOT NULL DEFAULT 10,
    image_path TEXT,
    updated_at INTEGER NOT NULL
);

CREATE TABLE customers (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    phone TEXT,
    address TEXT,
    orders_count INTEGER NOT NULL DEFAULT 0,
    total_spent REAL NOT NULL DEFAULT 0,
    updated_at INTEGER NOT NULL
);

CREATE TABLE transactions (
    id TEXT PRIMARY KEY, -- e.g. TXN-MXA9U132
    customer_id TEXT REFERENCES customers(id) ON DELETE SET NULL,
    customer_name_snapshot TEXT NOT NULL DEFAULT 'Walk-in',
    subtotal REAL NOT NULL,
    discount_type TEXT NOT NULL DEFAULT 'fixed', -- 'fixed' | 'percent'
    discount_value REAL NOT NULL DEFAULT 0,
    discount_amount REAL NOT NULL DEFAULT 0,
    tax_amount REAL NOT NULL DEFAULT 0,
    total_amount REAL NOT NULL,
    total_cost REAL NOT NULL,
    profit REAL NOT NULL,
    payment_method TEXT NOT NULL, -- 'Cash' | 'Card' | 'Mobile'
    status TEXT NOT NULL DEFAULT 'completed',
    created_at INTEGER NOT NULL
);

CREATE TABLE transaction_items (
    id TEXT PRIMARY KEY,
    transaction_id TEXT NOT NULL REFERENCES transactions(id) ON DELETE CASCADE,
    product_id TEXT REFERENCES products(id) ON DELETE SET NULL,
    product_name_snapshot TEXT NOT NULL,
    sku_snapshot TEXT,
    qty REAL NOT NULL,
    unit_cost REAL NOT NULL,
    unit_price REAL NOT NULL
);

CREATE TABLE purchases (
    id TEXT PRIMARY KEY,
    supplier_name TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'received', -- 'received' | 'pending'
    payment_method TEXT NOT NULL DEFAULT 'Cash',
    total_amount REAL NOT NULL,
    created_at INTEGER NOT NULL
);

CREATE TABLE purchase_items (
    id TEXT PRIMARY KEY,
    purchase_id TEXT NOT NULL REFERENCES purchases(id) ON DELETE CASCADE,
    product_id TEXT REFERENCES products(id) ON DELETE SET NULL,
    product_name_snapshot TEXT NOT NULL,
    qty REAL NOT NULL,
    unit_cost REAL NOT NULL
);

CREATE TABLE expenses (
    id TEXT PRIMARY KEY,
    expense_date INTEGER NOT NULL,
    description TEXT NOT NULL,
    category TEXT NOT NULL,
    amount REAL NOT NULL,
    created_at INTEGER NOT NULL
);

CREATE TABLE app_settings (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);
```

## 2. Universal ACID Sync & Rollback Rules (SQLite Transactions)

### A. Transactions (`transactions`, `transaction_items`, `products`, `customers`)
1. **Create (`commitSale`):** Inside `BEGIN IMMEDIATE`, deducts `qty` from `products.stock_qty`, increments `customers.orders_count` (`+1`) and `customers.total_spent` (`+total_amount`), and inserts `transactions` + `transaction_items`.
2. **Edit (`updateTransaction`):** Computes per-item `delta_qty = new_qty - old_qty`, adjusts `products.stock_qty` by `-delta_qty`, updates `customers.total_spent` by `new_total - old_total`, and updates `transactions` + `transaction_items`.
3. **Delete (`deleteTransaction`):** Reads `transaction_items`, adds `qty` back to `products.stock_qty` (where `product_id IS NOT NULL`), decrements `customers.orders_count` (`-1`) and `customers.total_spent` (`-total_amount`), and deletes the transaction (`ON DELETE CASCADE` removes `transaction_items`).

### B. Expenses (`expenses` -> P&L & Dashboard)
1. **Create / Edit / Delete Expense:** Commits inside SQLite and triggers reactive repository streams to recalculate the Expenses running total, Profit & Loss `Operating Expenses` & `Net Profit`, and `Revenue vs Expenses` / `Profit Trend` charts.

### C. Purchasing (`purchases`, `purchase_items`, `products`)
1. **Create / Receive Purchase:** When `status = 'received'`, adds each item's `qty` to `products.stock_qty` and updates inventory valuation.
2. **Edit Purchase:** Computes stock delta if quantities changed or if status transitioned between `pending` and `received`, updating `products.stock_qty` atomically.
3. **Delete Purchase:** If `status = 'received'`, subtracts each item's `qty` from `products.stock_qty` (`MAX(0, stock_qty - qty)`) and deletes the purchase record.
