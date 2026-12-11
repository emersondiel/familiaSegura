const { test, describe, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const rulesUnitTestingPath = require.resolve("@firebase/rules-unit-testing");
const firebaseCompat = require(require.resolve("firebase/compat/app", { paths: [rulesUnitTestingPath] })).default;
require(require.resolve("firebase/compat/firestore", { paths: [rulesUnitTestingPath] }));
const FieldValue = firebaseCompat.firestore.FieldValue;

const PROJECT_ID = "demo-no-project";
const GROUP_CODE = "FAM-ABC123";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

let testEnv;

function getFieldValue() {
  return FieldValue;
}

function validGroupPayload(db, ownerUid = ALICE_UID, groupCode = GROUP_CODE) {
  const fv = getFieldValue(db);
  return {
    id: `group_${groupCode.toLowerCase()}`,
    name: "Família Silva",
    inviteCode: groupCode,
    adminMemberId: "usr_alice001",
    ownerUid,
    memberUids: [ownerUid],
    createdAt: fv.serverTimestamp(),
    updatedAt: fv.serverTimestamp(),
  };
}

function validMemberPayload(db, memberId = "usr_alice001", firebaseUid = ALICE_UID) {
  const fv = getFieldValue(db);
  return {
    id: memberId,
    firebaseUid,
    fcmToken: "fcm_sample_token",
    name: "Alice Silva",
    relationship: "Administrador",
    role: "Administrador",
    avatarColorHex: "#0284C7",
    avatarInitials: "AS",
    latitude: -23.5632,
    longitude: -46.6538,
    batteryPercent: 92,
    isCharging: false,
    isOnline: true,
    speedKmh: 0.0,
    headingDegrees: 0.0,
    lastSeenTimestamp: Date.now(),
    isGhostMode: false,
    ghostModeUntilMillis: 0,
    isAdmin: true,
    currentZoneName: "Casa",
    email: "alice@example.com",
    status: "ACTIVE",
    isLiveSharingTemporary: false,
    temporaryShareDestination: "",
    updatedAt: fv.serverTimestamp(),
  };
}

function validAlertPayload(db, alertId = "alert_001", senderUid = ALICE_UID) {
  const fv = getFieldValue(db);
  return {
    id: alertId,
    senderUid,
    memberId: "usr_alice001",
    memberName: "Alice Silva",
    type: "SOS",
    title: "ALERTA SOS DE EMERGÊNCIA",
    description: "Alice acionou o botão de pânico.",
    timestamp: Date.now(),
    severity: "CRITICAL",
    isRead: false,
    latitude: -23.5632,
    longitude: -46.6538,
    serverTime: fv.serverTimestamp(),
  };
}

function validSosPayload(db, senderUid = ALICE_UID) {
  const fv = getFieldValue(db);
  return {
    active: true,
    alertId: "alert_sos_001",
    senderId: "usr_alice001",
    senderUid,
    senderName: "Alice Silva",
    latitude: -23.5632,
    longitude: -46.6538,
    timestamp: Date.now(),
    serverTime: fv.serverTimestamp(),
  };
}

function validSafeZonePayload(db, zoneId = "zone_home", ownerUid = ALICE_UID) {
  const fv = getFieldValue(db);
  return {
    id: zoneId,
    ownerUid,
    name: "Casa",
    category: "HOME",
    latitude: -23.5632,
    longitude: -46.6538,
    radiusMeters: 200,
    alertOnEnter: true,
    alertOnExit: true,
    colorHex: "#10B981",
    updatedAt: fv.serverTimestamp(),
  };
}

function validCalendarEventPayload(db, eventId = "evt_001", ownerUid = ALICE_UID) {
  const fv = getFieldValue(db);
  return {
    id: eventId,
    ownerUid,
    title: "Escola do Lucas",
    description: "Buscar no portão principal",
    dateMillis: Date.now(),
    timeString: "17:30",
    endTimeString: "18:00",
    recurrenceType: "WORKDAYS",
    recurrenceDaysOfWeek: [1, 2, 3, 4, 5],
    locationName: "Colégio Central",
    safeZoneId: "zone_school",
    assignedMemberId: "usr_alice001",
    assignedMemberName: "Alice Silva",
    invitedMemberIds: ["usr_alice001"],
    invitedMemberNames: ["Alice Silva"],
    category: "SCHOOL",
    isCompleted: false,
    reminderEnabled: true,
    reminderMinutesBefore: 15,
    updatedAt: fv.serverTimestamp(),
  };
}

describe("Família Segura Firestore Security Rules", () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: "127.0.0.1",
        port: 8085,
        rules: fs.readFileSync("firestore.rules", "utf8"),
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    await testEnv.cleanup();
  });

  test("unauthenticated users are denied on family_groups and all subcollections", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
    await assertSucceeds(aliceDb.doc(`family_groups/${GROUP_CODE}`).set(validGroupPayload(aliceDb)));

    const unauthDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(unauthDb.doc(`family_groups/${GROUP_CODE}`).get());
    await assertFails(unauthDb.doc("family_groups/FAM-NEW999").set(validGroupPayload(aliceDb, ALICE_UID, "FAM-NEW999")));
    await assertFails(unauthDb.collection(`family_groups/${GROUP_CODE}/members`).get());
    await assertFails(unauthDb.collection(`family_groups/${GROUP_CODE}/alerts`).get());
    await assertFails(unauthDb.collection(`family_groups/${GROUP_CODE}/safe_zones`).get());
    await assertFails(unauthDb.collection(`family_groups/${GROUP_CODE}/calendar_events`).get());
  });

  test("group creation, idempotent re-touch, Bob join via invite code, and Charlie non-member denial", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
    const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
    const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
    const fv = getFieldValue(aliceDb);

    const aliceGroupRef = aliceDb.doc(`family_groups/${GROUP_CODE}`);

    // 1. Alice creates the group (first-time ensureGroupMembership step 1: set)
    await assertSucceeds(aliceGroupRef.set(validGroupPayload(aliceDb, ALICE_UID)));

    // 2. Alice idempotently re-runs ensureGroupMembership: set fails on existing doc, fallback update succeeds (Action 1)
    await assertFails(aliceGroupRef.set(validGroupPayload(aliceDb, ALICE_UID)));
    await assertSucceeds(
      aliceGroupRef.update({
        memberUids: fv.arrayUnion(ALICE_UID),
        updatedAt: fv.serverTimestamp(),
      })
    );

    // 3. Alice can read her own group and list with array-contains filter
    await assertSucceeds(aliceGroupRef.get());
    await assertSucceeds(
      aliceDb.collection("family_groups").where("memberUids", "array-contains", ALICE_UID).get()
    );

    // 4. Unfiltered collection list is denied (no collection dump)
    await assertFails(aliceDb.collection("family_groups").get());

    // 5. Charlie (non-member) cannot read group or subcollections
    await assertFails(charlieDb.doc(`family_groups/${GROUP_CODE}`).get());
    await assertFails(charlieDb.collection(`family_groups/${GROUP_CODE}/members`).get());

    // 6. Bob joins group using invite code: set fails on existing doc, fallback update succeeds (Action 2)
    await assertFails(bobDb.doc(`family_groups/${GROUP_CODE}`).set(validGroupPayload(bobDb, BOB_UID)));
    await assertSucceeds(
      bobDb.doc(`family_groups/${GROUP_CODE}`).update({
        memberUids: fv.arrayUnion(BOB_UID),
        updatedAt: fv.serverTimestamp(),
      })
    );

    // 8. Bob can now read group and list subcollections
    await assertSucceeds(bobDb.doc(`family_groups/${GROUP_CODE}`).get());
    await assertSucceeds(bobDb.collection(`family_groups/${GROUP_CODE}/members`).get());

    // 9. Bob cannot overwrite ownerUid
    await assertFails(
      bobDb.doc(`family_groups/${GROUP_CODE}`).update({
        ownerUid: BOB_UID,
        updatedAt: fv.serverTimestamp(),
      })
    );

    // 10. Non-owner Bob cannot delete group, but can leave group (Action 3)
    await assertFails(bobDb.doc(`family_groups/${GROUP_CODE}`).delete());
    await assertSucceeds(
      bobDb.doc(`family_groups/${GROUP_CODE}`).update({
        memberUids: fv.arrayRemove(BOB_UID),
        updatedAt: fv.serverTimestamp(),
      })
    );
    await assertFails(bobDb.doc(`family_groups/${GROUP_CODE}`).get());
  });

  test("subcollections CRUD works for members and rejects non-members, ghost fields, and spoofed UIDs", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
    const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
    const fv = getFieldValue(aliceDb);

    await assertSucceeds(aliceDb.doc(`family_groups/${GROUP_CODE}`).set(validGroupPayload(aliceDb, ALICE_UID)));

    // Members
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/members/usr_alice001`).set(validMemberPayload(aliceDb))
    );
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/members/usr_alice001`).update({
        isGhostMode: true,
        ghostModeUntilMillis: Date.now() + 3600000,
        updatedAt: fv.serverTimestamp(),
      })
    );
    await assertFails(
      charlieDb.doc(`family_groups/${GROUP_CODE}/members/usr_charlie`).set(validMemberPayload(charlieDb, "usr_charlie", CHARLIE_UID))
    );
    // Ghost field injection denied
    await assertFails(
      aliceDb.doc(`family_groups/${GROUP_CODE}/members/usr_alice001`).update({
        injectedField: "hack",
        updatedAt: fv.serverTimestamp(),
      })
    );

    // Alerts
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/alerts/alert_001`).set(validAlertPayload(aliceDb, "alert_001", ALICE_UID))
    );
    // Spoofed senderUid denied
    await assertFails(
      aliceDb.doc(`family_groups/${GROUP_CODE}/alerts/alert_002`).set(validAlertPayload(aliceDb, "alert_002", BOB_UID))
    );

    // Emergency SOS
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/emergency_sos/latest`).set(validSosPayload(aliceDb, ALICE_UID))
    );
    await assertFails(
      aliceDb.doc(`family_groups/${GROUP_CODE}/emergency_sos/latest`).set(validSosPayload(aliceDb, BOB_UID))
    );

    // Safe Zones
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/safe_zones/zone_home`).set(validSafeZonePayload(aliceDb, "zone_home", ALICE_UID))
    );
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/safe_zones/zone_home`).set({
        ...validSafeZonePayload(aliceDb, "zone_home", ALICE_UID),
        radiusMeters: 300,
      })
    );
    await assertFails(
      aliceDb.doc(`family_groups/${GROUP_CODE}/safe_zones/zone_bad`).set({
        ...validSafeZonePayload(aliceDb, "zone_bad", ALICE_UID),
        radiusMeters: 999999,
      })
    );
    await assertSucceeds(aliceDb.doc(`family_groups/${GROUP_CODE}/safe_zones/zone_home`).delete());

    // Calendar Events
    await assertSucceeds(
      aliceDb.doc(`family_groups/${GROUP_CODE}/calendar_events/evt_001`).set(validCalendarEventPayload(aliceDb, "evt_001", ALICE_UID))
    );
    await assertSucceeds(aliceDb.doc(`family_groups/${GROUP_CODE}/calendar_events/evt_001`).delete());
  });

  test("rejects future timestamps and oversized strings", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
    await assertSucceeds(aliceDb.doc(`family_groups/${GROUP_CODE}`).set(validGroupPayload(aliceDb, ALICE_UID)));

    const futureDate = new Date(Date.now() + 600_000);
    await assertFails(
      aliceDb.doc(`family_groups/${GROUP_CODE}/safe_zones/zone_future`).set({
        ...validSafeZonePayload(aliceDb, "zone_future", ALICE_UID),
        updatedAt: futureDate,
      })
    );

    await assertFails(
      aliceDb.doc(`family_groups/${GROUP_CODE}/safe_zones/zone_big`).set({
        ...validSafeZonePayload(aliceDb, "zone_big", ALICE_UID),
        name: "A".repeat(200),
      })
    );
  });
});
