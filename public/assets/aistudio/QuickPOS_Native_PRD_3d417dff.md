# Product Requirements Document (PRD): QuickPOS (Native Offline-First Point of Sale & Trading Management App)

## 1. Executive Summary & Product Overview
**QuickPOS (v1.0)** is a **100% offline-first native mobile and desktop application** (Android `.apk`/`.aab`, iOS `.ipa`, Windows `.exe`, macOS `.dmg`) for Point of Sale (POS), inventory, purchasing, customer, and financial reporting, designed for wholesale and retail trading businesses (demonstrated with **A.H Traders**). All application binaries, UI screens, local SQLite databases, native barcode generators, PDF exports, and biometric/password security live natively on the user's device—requiring **zero internet connectivity, web browsers, external servers, or cloud accounts** to install, launch, transact, print receipts, or generate reports.

### Core Value Proposition
* **True Native App Experience (Android, iOS & Desktop):** Distributed as a standalone native installable binary (e.g., React Native / Flutter / Kotlin & Swift, or Tauri/Capacitor native shell) with hardware-accelerated scrolling, native navigation transitions, native file system access, and OS-level Bluetooth/USB thermal printer support.
* **100% Offline Operation (Zero Internet Dependency):** Powered by an embedded local **SQLite** database (with WAL mode and ACID transactions) and bundled native assets. Every screen, search query, calculation, chart, barcode, and PDF export works instantaneously in Airplane Mode with zero network permissions required.
* **Fast Counter & Order Checkout:** Searchable product catalog, category filtering, live stock counts, customer selection (walk-in or account/credit customers), fixed (`PKR`) or percentage (`%`) discounts, tax display, and multiple payment modes (`Cash`, `Card`, `Mobile`).
* **Universal Atomic CRUD & Bidirectional Ledger Sync Across All Modules:** Every create, edit, and delete operation across **Transactions, Expenses, Purchasing, Products, and Customers** executes inside an atomic SQLite transaction (`BEGIN IMMEDIATE ... COMMIT`), automatically synchronizing inventory levels, Profit & Loss (P&L) statements, Dashboard KPIs, charts, and customer/supplier balances in real time.
* **Native Receipts & Thermal/PDF Printing:** Post-checkout confirmation screen with transaction ID, timestamp, itemized breakdown, natively rendered barcode, `Done` action, and direct native OS print dialog / ESC-POS Bluetooth/USB thermal printer & PDF export.
* **Local Backup & Restore (Offline Portability):** Export and import full encrypted or plain SQLite/JSON/ZIP snapshots directly to device storage, SD card, USB OTG, or local share sheet without cloud sync.
* **Hardware-Backed Native Security:** Native lock screen with OS Keystore/Keychain-backed password hashing and native platform biometric authentication (Android `BiometricPrompt` / iOS `LocalAuthentication` Face ID & Touch ID).

---

## 2. Target Users & Personas

| Persona | Role & Context | Primary Needs |
| :--- | :--- | :--- |
| **Business Owner / Trader** | Operates in shops, markets, or warehouses with unreliable or no internet; oversees stock valuation, supplier purchases, margins, and profitability | Native mobile/tablet reliability, 100% offline SQLite storage, accurate P&L, COGS vs. revenue tracking, automatic stock & financial rollbacks across all modules, local SD/USB backup/restore |
| **Sales Cashier / Counter Operator** | Processes daily walk-in and repeat customer orders quickly at the counter | Instant native search/filtering, clear stock availability, customer assignment, discount & payment selection, direct thermal/PDF receipt printing |
| **Inventory / Purchase Clerk** | Receives incoming supplier stock and updates product catalog records | Native offline logging of supplier purchases, automatic stock increments/reversals on purchase receipt/edit/delete, updating SKUs, costs, and stock levels |

---

## 3. Functional Requirements & Feature Specifications

### 3.1 Native Platform & Offline-First Architecture
* **Standalone Native Packaging:**
  * **Android:** APK / AAB targeting Android 8.0+ (API 26+), supporting phones, tablets, and Android POS handheld terminals (e.g., Sunmi, PAX) with built-in thermal printers and barcode scanners.
  * **iOS / iPadOS:** Native IPA targeting iOS 15.0+ for iPhone and iPad counter setups.
  * **Desktop (Optional Companion):** Windows (`.exe`/`.msi`) and macOS (`.dmg`) builds sharing the identical SQLite schema and backup format.
* **Zero Network Permissions & Zero External Dependencies:**
  * Declare no `INTERNET` dependency for core functionality; bundle all fonts, icons, charting engines, barcode renderers, and native PDF generators inside the app binary.
* **Embedded Local SQLite Database:**
  * Store all entities (`products`, `customers`, `transactions`, `transaction_items`, `purchases`, `purchase_items`, `expenses`, `settings`, `biometric_keys`) in a local SQLite database with Write-Ahead Logging (`PRAGMA journal_mode=WAL;`) and foreign-key enforcement (`PRAGMA foreign_keys=ON;`).
  * Store product photos inside the app's private native file directory (`appData/product_images/`) with compressed thumbnails referenced by relative path in SQLite—avoiding database bloat and ensuring instant offline rendering.
* **Native File System Backup & Restore (Settings Integration):**
  * **Export Full Backup:** Package the SQLite database file (via `VACUUM INTO`) and `product_images/` directory into a timestamped `.zip` archive saved via the native OS file picker or Share Sheet.
  * **Restore from Backup:** Pick a local `.zip` backup file via the native file picker, validate schema version and checksums, and atomically swap/restore the local database.

### 3.2 Universal Cross-Module Synchronization & Rollback Engine
All mutations across the native app execute inside atomic SQLite transactions (`BEGIN IMMEDIATE ... COMMIT`) and notify reactive UI stores so every screen stays 100% consistent:

| Module Action | Inventory / Stock Impact | Financial & P&L Impact | Dashboard & Directory Impact |
| :--- | :--- | :--- | :--- |
| **Transaction Created** | Deducts sold item quantities from `products.stock_qty` | Adds Revenue, COGS, and Gross/Net Profit | Increments Total Revenue, Total Profit, Total Orders, Payment breakdown, and Customer `orders_count` & `total_spent` |
| **Transaction Edited** | Adjusts `products.stock_qty` by `-delta_qty` (`new_qty - old_qty`) | Recalculates Revenue, COGS, and Profit delta | Updates Dashboard KPIs, charts, and Customer `total_spent` by net delta |
| **Transaction Deleted** | Restores all sold item quantities back into `products.stock_qty` & re-enables POS items | Deducts Revenue, COGS, and Profit from P&L | Decrements Total Revenue, Total Profit, Total Orders, Payment breakdown, and Customer `orders_count` (`-1`) & `total_spent` |
| **Expense Created** | No stock change | Adds to Operating Expenses; deducts from Net Profit | Updates Expense ledger running total and P&L Operating Expenses / Net Profit |
| **Expense Edited** | No stock change | Adjusts Operating Expenses and Net Profit by `new_amount - old_amount` | Immediately updates Expense running total and P&L charts/cards |
| **Expense Deleted** | No stock change | Removes amount from Operating Expenses; restores Net Profit (`+amount`) | Removes row, updates Expense running total (`Total: ...`), and updates P&L statement/charts |
| **Purchase Created / Received** | Adds purchased quantities to `products.stock_qty` (when status is `received`) | Updates Stock Value (Cost & Selling) | Increments Total Purchases, Received/Pending counts, and Total Spent |
| **Purchase Edited / Status Changed** | Adjusts `products.stock_qty` if quantities change or status toggles between `pending` and `received` | Updates Stock Value (Cost & Selling) | Updates Purchase KPIs, Total Spent, and product stock counts |
| **Purchase Deleted** | Reverses received stock quantities (`-purchased_qty`, clamped safely at `>= 0` with warning if already sold) | Adjusts Stock Value (Cost & Selling) | Decrements Total Purchases, Received/Pending count, and Total Spent |
| **Product Edited / Deleted** | Updates SKU, cost, selling price, or removes item from catalog/POS | Recalculates Stock Value (Selling & Cost) | Updates Low-Stock alerts and preserves historical transaction line-item snapshots cleanly |
| **Customer Edited / Deleted** | No stock change | Preserves historical transaction totals (retains `customer_name_snapshot` on past orders) | Updates Customer count and directory |

### 3.3 Native Authentication & Hardware Security
* **Native Lock Screen Gate:** Prompt users with a native lock screen ("POS Terminal — Enter your password to continue") on cold launch and after configurable background inactivity timeout. Verify password against a salted cryptographic hash stored in **Android Keystore / iOS Keychain**.
* **Native Biometric Authentication (Settings Integration):** Support registering up to 3 labeled device biometrics (e.g., *Owner*, *Staff 1*, tracking `0/3 used`) via native **Android `BiometricPrompt` / iOS `LocalAuthentication` (Fingerprint / Touch ID / Face ID)**—completely offline with zero server dependencies.

### 3.4 Native Navigation & Workspace Shell
* **Native Slide-Out Navigation Drawer:** Accessible via a hamburger menu icon from top-level views, displaying:
  * Business brand header (e.g., **A.H TRADERS** — *Point of Sale*) and close (`X`) control.
  * Navigation links: **Dashboard**, **POS Terminal**, **Products**, **Customers**, **Transactions**, **Profit & Loss**, **Expenses**, **Purchasing**, and **Settings**.
  * App version indicator (`QuickPOS v1.0`).
* **Consistent Header & Native Export Actions:** Provide clear screen titles, navigation triggers, instant SQLite search bars, and native **Export PDF** actions (opening native share/save sheet) across operational and reporting views.

### 3.5 Dashboard
* **KPI Summary Cards:** Compute and display real-time metrics directly via indexed SQLite aggregate queries (reacting immediately to any transaction, expense, purchase, product, or customer change):
  * **Total Revenue**
  * **Total Profit**
  * **Total Orders**
  * **Customers** count alongside a **low-stock items** alert summary (e.g., `21 low stock items`).
* **Native Visual Analytics:** Render smooth 60fps charts using a native charting library (no webviews or external chart CDNs):
  * **Revenue & Profit (7 Days):** Time-series chart comparing revenue and profit across recent days.
  * **Payment Methods:** Donut/ring chart breaking down payment distribution (`Cash`, `Card`, `Mobile`).
* **Recent Transactions Feed:** List recent orders showing Transaction ID (`TXN-...`), customer name or `Walk-in`, item count, and total amount.
* **Native PDF Export:** Generate and save/share dashboard summary PDFs natively on-device.

### 3.6 POS Terminal, Cart & Native Receipt Printing
* **Product Discovery & Hardware Scanner Support:**
  * Instant SQLite FTS/indexed search bar (`Search products...`) by product name or SKU.
  * Optional camera barcode scan button or USB/Bluetooth hardware barcode scanner input to add items directly to the cart.
  * Category filter dropdown (defaulting to `All Categories`).
* **Product Catalog Cards:** Display local product image (or bundled native placeholder), title, category (e.g., `Food & Beverage`), unit selling price, and remaining stock count (e.g., `90 left`, `0 left`, `117 left`) reflecting real-time deductions and rollbacks.
* **Shopping Cart Bottom Sheet / Modal:**
  * Floating/docked cart trigger displaying current item count badge (e.g., `1`) and sheet header showing `Cart (X items)`, `Clear all` action, and close (`X`) control.
  * **Customer Selector:** Scrollable native picker defaulting to `Walk-in Customer`, listing saved customers/accounts (such as `Fiaz sath wala`, `Irfan waseem block`, `Jahanzeb`, `Ghulam Nabi store`, `Qari`, `Awais`, `Naveed`, `Faisal`, `Haji sab`, `mustafa`) for order attribution.
  * **Line-Item Controls:** Display item name, unit price (`PKR ... ea.`), decrement (`-`) button, editable/displayed quantity, increment (`+`) button, calculated line total, and per-item delete (trash) icon.
  * **Discount Controls:** Discount mode selector (`PKR` fixed amount or `%` percentage) paired with a numeric `Discount` input field.
  * **Order Totals:** Display `Subtotal`, `Tax`, and `Total` formatted in the active currency.
  * **Payment Method Selector:** Selectable payment mode tiles for `Cash`, `Card`, and `Mobile`.
  * **Atomic Checkout Action:** Primary `Charge <Amount>` CTA button that commits the transaction inside an atomic SQLite transaction, deducts item quantities from inventory, updates customer totals, and transitions immediately to the receipt modal.
  * **Empty State:** Show a clear empty state (`Cart is empty`) when no items are in the cart.
* **Transaction Complete Receipt Modal & Native Printing:**
  * Display `Transaction Complete` confirmation with business name (`A.H TRADERS`), local device date/time stamp (`DD/MM/YYYY, HH:MM:SS`), locally generated unique transaction ID (e.g., `TXN-MXA9U132`), total paid amount, payment method (`Cash` / `Card` / `Mobile`), itemized list with quantities and prices, total summary, and a **natively rendered vector barcode** (Code128/EAN).
  * Provide `Print` (supporting both **Android/iOS Native Print Spooler / Save as PDF** and **direct ESC/POS Bluetooth/USB 58mm & 80mm thermal receipt printing**) and `Done` (returning to the POS Terminal with a cleared cart) controls.

### 3.7 Products & Inventory Management
* **Inventory Valuation Summary Cards:**
  * **Total Products** count.
  * **Stock Value (Selling):** Aggregate retail/selling value of current stock.
  * **Stock Value (Cost):** Aggregate cost basis of current stock.
* **Product Catalog Operations:**
  * Instant SQLite search by name, SKU, or category.
  * `+ Add Product` flow to create new items (name, SKU, category, cost price, selling price, initial stock quantity, optional camera/gallery photo compressed and saved to local app storage).
  * List/table view displaying Product Name, SKU, Category, Cost, Selling Price, Stock Quantity (supporting whole and decimal quantities, e.g., `50.5` or `0`), and **Edit** / **Delete** actions.
  * Native `Export PDF` for product inventory reports.

### 3.8 Customer Management
* **Customer Directory:**
  * Instant SQLite search by name/contact.
  * `+ Add Customer` flow to create customer profiles.
  * Customer cards/rows displaying Customer Name, **Orders** count, **Total Spent**, and **Edit** / **Delete** actions.
  * Native `Export PDF` for customer records.

### 3.9 Transactions History & Automatic Rollback Rules
* **Transaction Search & Export:** Instant SQLite search by transaction ID, customer, or details; native export via `Export PDF`.
* **Transaction Records:** Display:
  * Transaction ID (`Txn #`, e.g., `TXN-MVGXA3R8`)
  * Date and time (`DD/MM/YYYY, HH:MM:SS`)
  * Customer name (or `Walk-in`)
  * Number of items
  * Profit earned on the transaction
  * Status badge (e.g., `completed`)
  * Row actions: **View** details (eye icon), **Edit** (pencil icon), and **Delete** (trash icon).
* **Automatic Stock & Ledger Reversal on Transaction Delete / Edit:**
  * **Confirmation Prompt:** Deleting a transaction displays a native confirmation dialog informing the user that the order will be removed and sold items will be returned to stock.
  * **Automatic Inventory Restoration:** Upon deleting a transaction, every line item's sold quantity is atomically added back to `products.stock_qty` in SQLite (`Products` screen and `POS Terminal` availability cards immediately reflect the restored quantity, re-enabling out-of-stock items if quantity becomes `> 0`).
  * **Automatic Financial & Analytics Rollback:** Deleting a transaction automatically deducts the transaction's revenue, COGS, and profit from **Dashboard KPIs**, **7-Day Revenue & Profit** charts, **Payment Methods** breakdown, and **Profit & Loss (P&L)** totals.
  * **Customer Profile Sync:** If the deleted transaction was linked to a named customer account (not `Walk-in`), automatically decrement that customer's **Orders** count (`-1`) and subtract the transaction total from their **Total Spent**.
  * **Proportional Adjustment on Transaction Edit:** If a transaction is edited (e.g., item quantities increased/decreased or items removed), calculate the net delta per item and atomically adjust inventory stock, profit, and customer spend accordingly.
  * **Graceful Handling of Deleted Catalog Products:** If a product from a deleted transaction was previously removed from the catalog, complete the transaction deletion cleanly without throwing foreign-key or null-reference errors.

### 3.10 Profit & Loss (P&L) Statement
* **Date Range Filtering:** Interactive native date-range selector with calendar pickers and quick presets (e.g., `Last 7d`, `Last 30d`, `Last 90d`, `This Year`).
* **Top-Level Financial Cards:**
  * **Total Revenue**
  * **Gross Profit** (with `% margin`)
  * **Operating Expenses**
  * **Net Profit** (with `% margin`)
* **Income Statement Breakdown:** Structured accounting view showing `Revenue`, `Cost of Goods Sold (COGS)`, `Gross Profit`, `Operating Expenses` (`Total Expenses` or empty state when none are recorded), and `Net Profit / (Loss)`.
* **Native Trend Charts:**
  * **Revenue vs Expenses:** Multi-series comparison across Revenue, COGS, and Expenses.
  * **Profit Trend:** Trend line over the selected period.
* **Native PDF Export:** Generate and save/share a clean `PDF` statement natively for the selected period.

### 3.11 Expenses Management & Automatic P&L Synchronization
* **Expense Tracking Controls:** Instant SQLite search (`Search expenses...`), running expense total (`Total: ...`), native `Export PDF`, and `+ Add Expense`.
* **Expense Ledger:** Tabular view with columns for `Date`, `Description`, `Category`, `Amount`, and `Actions` (edit/delete), plus an empty state (`No expenses found`) when no matching expenses exist.
* **Automatic Synchronization on Add, Edit & Delete:**
  * Adding an expense immediately updates the running `Total` header, adds the amount to `Operating Expenses` in the **Profit & Loss (P&L)** statement and `Revenue vs Expenses` chart, and reduces `Net Profit` accordingly.
  * Editing an expense's amount, category, or date immediately recalculates the running total and updates P&L Operating Expenses, Net Profit, and date-filtered charts.
  * Deleting an expense (with native confirmation dialog) immediately removes it from the ledger, subtracts its amount from the running total and P&L `Operating Expenses`, and restores `Net Profit` (`+amount`) across all reports.

### 3.12 Purchasing (Supplier Procurement) & Automatic Stock Synchronization
* **Purchase Summary KPIs:**
  * **Total Purchases** count
  * **Received** order count
  * **Pending** order count
  * **Total Spent** across purchases
* **Purchase Order Management:**
  * `+ New Purchase` button to log supplier orders offline.
  * Instant SQLite search by supplier name or reference.
  * Expandable purchase items showing Supplier name, fulfillment status badge (e.g., `received`), date, payment method (e.g., `Cash`), item count, total amount, and expandable line-item details.
  * Native `Export PDF` for purchase records.
* **Automatic Stock & Valuation Sync on Create, Edit & Delete:**
  * Creating a `received` purchase (or marking a `pending` purchase as `received`) atomically increments each item's `stock_qty` in `products` and updates Inventory Valuation cards.
  * Editing a purchase order recalculates stock deltas and `Total Spent`.
  * Deleting a purchase order atomically reverses any stock quantities that had been added upon receipt, updates `Total Purchases`, `Received`/`Pending` counts, and `Total Spent`, and recalculates inventory stock valuation.

### 3.13 Settings, Native Backup & Danger Zone
* **App Password Management:** View active status (`Active`), change password (`Current Password`, `New Password` with minimum 4 characters, `Confirm Password`, `Change Password` button), or `Remove` password protection—stored securely in OS Keystore/Keychain.
* **Biometric Fingerprint Management:** Register new device biometrics with a label (e.g., `Owner`, `Staff 1`), track slot usage (e.g., `0/3 used`), and trigger native OS biometric enrollment.
* **Business Profile Settings:** Edit and save `Business Name *`, `Phone`, and `Address` locally via `Save Settings`.
* **Currency Configuration:** Select currency symbol from supported options (including `PKR — Pakistani Rupee`, `$ — US Dollar`, `€ — Euro`, `£ — British Pound`, `AED — UAE Dirham`, `SAR — Saudi Riyal`, `INR — Indian Rupee`, `BDT — Bangladeshi Taka`, `TRY — Turkish Lira`, `MYR — Malaysian Ringgit`) and click `Save Currency`.
* **Native Data Backup & Restore:**
  * `Export Backup File` (exports full `.zip` backup containing SQLite DB + product images via native file saver/share sheet).
  * `Import / Restore Backup` (picks `.zip` backup file from local storage/SD card/USB to restore all records offline).
* **Danger Zone:** Provide irreversible local bulk-deletion actions (`Delete all Products`, `Delete all Transactions`, `Delete all Expenses`) with explicit native confirmation dialogs to prevent accidental data loss, immediately resetting related KPIs and P&L figures upon execution.

---

## 4. Non-Functional Requirements & Quality Improvements

### 4.1 100% Offline Native Readiness & Zero External Dependencies
* **Zero Network Calls at Runtime:** Bundle all fonts, icons, charting libraries, native barcode renderers, and native PDF generation libraries inside the compiled app binary.
* **Airplane Mode Acceptance Test:** Cold launch, biometric/password unlock, product creation with camera/gallery photos, POS checkout, barcode generation, thermal/PDF receipt printing, CRUD rollbacks across transactions/expenses/purchases, P&L charts, and PDF exports must pass end-to-end testing in Airplane Mode with zero network requests.

### 4.2 Native Performance & Responsiveness
* Maintain sub-16ms (60fps) scrolling on product grids and transaction/expense ledgers with 10,000+ local SQLite records via indexed queries and virtualized lists.
* Compress captured/selected product images natively (max 400×400px JPEG/WebP) before saving to app storage to keep storage usage minimal.

### 4.3 Data Integrity, Dedicated Receipt PDF Layout & Currency Consistency *(Observed Defect Remediation)*
* **ACID SQLite Transactions:** Wrap all create, edit, and delete operations across `transactions`, `expenses`, `purchases`, `products`, and `customers` inside single `BEGIN IMMEDIATE ... COMMIT` SQLite transactions so partial writes or crashes never cause drift.
* **Clean Native Receipt Layout:** Generate receipts using a dedicated native receipt template (both for 58mm/80mm thermal printers and single-page PDF export) so output never includes modal close icons (`x`), `Print`/`Done` buttons, or blank overflow pages.
* **Currency Formatting Consistency:** Enforce the selected global currency (e.g., `PKR`) consistently across *all* modules—including Dashboard, POS Terminal cart/discounts/checkout, Receipts, Products, Customers, Transactions, Profit & Loss, Expenses, Purchasing, and exported PDFs.
* **Destructive Action Safeguards:** Require native confirmation dialogs (and optional biometric/password re-verification) before executing `Delete All` actions in the Danger Zone, prompting the user to export a local backup first.

---

## 5. Suggested Next Steps & Milestones (Phased Rollout)
1. **Phase 1 — Native Shell, SQLite Foundation, Core POS & Receipts:** Native project setup (Flutter / React Native / Kotlin+Swift), SQLite schema with WAL mode, OS Keystore/Biometric lock screen, navigation drawer, Products CRUD (with local image storage), Customers CRUD, and POS Terminal with customer selection, `PKR`/`%` discounts, `Cash`/`Card`/`Mobile` payment modes, and native barcode receipt + thermal/PDF print flow.
2. **Phase 2 — Universal Atomic Sync (Transactions, Expenses & Purchasing):** Completed sales ledger, Expenses ledger, and Purchasing module with ACID SQLite create/edit/delete synchronization across inventory stock, customer balances, and P&L statements.
3. **Phase 3 — Native Financial Reporting & PDF Exports:** Local Dashboard KPIs & native charts, P&L statement with date presets and COGS/margin math, and native on-device PDF export across all modules.
4. **Phase 4 — Native Backup Portability & Hardening:** Local `.zip` SQLite + images backup export & restore, clean receipt PDF/thermal templates, unified currency formatting across Purchasing and all other modules, and Airplane Mode QA sign-off.
