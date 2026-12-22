db = db.getSiblingDB("crm");

db.profiles.insertMany([
  {
    userId: "42",
    displayName: "Ada Lovelace",
    email: "ada@example.org",
    address: { city: "London", country: "UK" },
    interests: ["mathematics", "music"],
    internalScore: 87,
    createdAt: new Date("2024-03-01T09:00:00Z")
  },
  {
    userId: "43",
    displayName: "Alan Turing",
    email: "alan@example.org",
    address: { city: "Wilmslow", country: "UK" },
    interests: ["chess"],
    internalScore: 42,
    createdAt: new Date("2024-04-12T14:30:00Z")
  }
]);

db.notes.insertMany([
  { userId: "42", text: "Asked for a call back", writtenAt: new Date("2025-01-10T11:00:00Z") },
  { userId: "42", text: "Invoice sent", writtenAt: new Date("2025-02-02T15:20:00Z") },
  { userId: "43", text: "Newsletter subscriber", writtenAt: new Date("2025-03-05T09:45:00Z") }
]);
