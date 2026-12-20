// Manual seed for the CMS stub (no startup seeding, no provisioning endpoint).
// Run with:
//   docker exec -i mongodb mongosh --quiet "mongodb://localhost:27017/wc_bank_cms" < scripts/seed-cards.js
db.cards.deleteMany({});
db.cards.insertMany([
  {
    _id: "CMS-0001",
    appCardId: "APP-0001",
    customerId: "CUST-1001",
    status: "UNLOCKED",
    online: true,
    overseas: false,
    atm: true,
    perTransactionLimit: NumberDecimal("5000.00")
  },
  {
    _id: "CMS-0002",
    appCardId: "APP-0002",
    customerId: "CUST-1001",
    status: "UNLOCKED",
    online: false,
    overseas: true,
    atm: false,
    perTransactionLimit: NumberDecimal("2500.50")
  },
  {
    _id: "CMS-0003",
    appCardId: "APP-0003",
    customerId: "CUST-2002",
    status: "LOCKED",
    online: true,
    overseas: true,
    atm: true,
    perTransactionLimit: NumberDecimal("10000.00")
  }
]);
