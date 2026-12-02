const { onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");

admin.initializeApp();

/**
 * FETCH USER ROLE
 * Only fetches from Auth Custom Claims
 */
exports.getUserRole = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Must be logged in.");
  }

  const email = request.data.email;
  if (!email) {
    throw new HttpsError("invalid-argument", "Email required.");
  }

  try {
    const user = await admin.auth().getUserByEmail(email);
    const callerRole = (request.auth.token.role || "").toLowerCase();
    const isAdmin = callerRole === "admin";
    const isSelf = request.auth.token.email === email;

    if (!isAdmin && !isSelf) {
        throw new HttpsError("permission-denied", "Unauthorized.");
    }

    const role = (user.customClaims && user.customClaims.role) || "student";
    return { role: role };
  } catch (error) {
    console.error("Error fetching user role:", error);
    throw new HttpsError("internal", "Error fetching user role.");
  }
});

/**
 * SET USER ROLE
 * ONLY updates Auth Custom Claims.
 * Database update is handled by the Android app to ensure ID consistency.
 */
exports.setUserRole = onCall({ region: "us-central1" }, async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Must be logged in.");
  }

  const callerRole = (request.auth.token.role || "").toLowerCase();
  if (callerRole !== "admin") {
    throw new HttpsError("permission-denied", "Admin only.");
  }

  const { email, role } = request.data;
  if (!email || !role) {
    throw new HttpsError("invalid-argument", "Email and role are required.");
  }

  const targetRole = role.toLowerCase();

  try {
    const userToModify = await admin.auth().getUserByEmail(email);

    // 1. Set Custom Claims in Auth (This is the secure part)
    await admin.auth().setCustomUserClaims(userToModify.uid, { role: targetRole });

    // 2. DATABASE UPDATE REMOVED:
    // The Android app handles this using the correct internal key to prevent
    // duplicate "Unknown" accounts.

    return { message: `Success! ${email} custom claims updated to ${targetRole}.` };
  } catch (error) {
    console.error("Error setting role:", error);
    throw new HttpsError("internal", "Error setting role.");
  }
});
