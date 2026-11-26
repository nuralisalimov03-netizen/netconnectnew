const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "nuralisalimov03@gmail.com";
const USER_A_UID = "user_alpha";
const USER_B_UID = "user_beta";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated requests are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("servers").where("active", "==", true).get());
  await assertFails(db.collection("app_config").doc("global").get());
  await assertFails(db.collection("users").doc(USER_A_UID).get());
  await assertFails(db.collection("broadcasts").where("active", "==", true).get());
  await assertFails(db.collection("custom_themes").get());
  await assertFails(db.collection("audit_logs").get());
  await assertFails(db.collection("active_sessions").where("userId", "==", USER_A_UID).get());
});

test("Spoofed admin email without email_verified cannot access admin privileges", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  const now = pastDate();
  await assertFails(
    spoofDb.collection("servers").doc("srv_1").set({
      name: "Spoof Server",
      region: "DE",
      protocol: "VLESS",
      clientSource: "HIDDIFY",
      host: "1.2.3.4",
      port: 443,
      rawUri: "vless://11111111-1111-1111-1111-111111111111@1.2.3.4:443#Spoof",
      pingMs: 42,
      active: true,
      updatedBy: ADMIN_EMAIL,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(spoofDb.collection("audit_logs").get());
});

test("Servers: Admin can manage all 13 protocols and speedBps; user can only read active servers", async () => {
  const admDb = adminContext().firestore();
  const userDb = testEnv.authenticatedContext(USER_A_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    admDb.collection("servers").doc("srv_hiddify").set({
      name: "Frankfurt Core",
      region: "Germany",
      protocol: "VLESS",
      clientSource: "HIDDIFY",
      host: "de.netconnect.example",
      port: 443,
      rawUri: "vless://11111111-1111-1111-1111-111111111111@de.netconnect.example:443?security=tls#Frankfurt",
      pingMs: 38,
      speedBps: 5242880,
      active: true,
      notes: "Primary VLESS node",
      updatedBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  for (const [docId, proto, source, uri] of [
    ["srv_trojan", "TROJAN", "V2RAY", "trojan://pass@tr.example.com:443#Trojan"],
    ["srv_vmess", "VMESS", "V2RAY", "vmess://eyJhZGQiOiJ2bS5leGFtcGxlLmNvbSIsInBvcnQiOiI0NDMiLCJpZCI6IjExMTExMTExIn0="],
    ["srv_hy2", "HYSTERIA2", "HIDDIFY", "hysteria2://pass@hy2.example.com:443#Hy2"],
    ["srv_hy1", "HYSTERIA", "CUSTOM", "hysteria://hy1.example.com:443?auth=secret#Hy1"],
    ["srv_tuic", "TUIC", "HIDDIFY", "tuic://uuid:pass@tuic.example.com:443#Tuic"],
    ["srv_wg", "WIREGUARD", "CUSTOM", "wireguard://privkey=@wg.example.com:51820?publickey=pubkey&address=10.0.0.2/32#WG"],
    ["srv_anytls", "ANYTLS", "CUSTOM", "anytls://pass@anytls.example.com:443#AnyTLS"],
    ["srv_shadowtls", "SHADOWTLS", "CUSTOM", "shadowtls://pass@stls.example.com:443?sni=cdn.example.com#ShadowTLS"],
    ["srv_socks", "SOCKS", "CUSTOM", "socks://user:pass@socks.example.com:1080#SOCKS5"],
    ["srv_http", "HTTP_PROXY", "CUSTOM", "http://user:pass@proxy.example.com:8080#HTTP"],
    ["srv_ssh", "SSH", "CUSTOM", "ssh://user:pass@ssh.example.com:22#SSH"],
  ]) {
    await assertSucceeds(
      admDb.collection("servers").doc(docId).set({
        name: `Node ${proto}`,
        region: "EU",
        protocol: proto,
        clientSource: source,
        host: "eu.example.com",
        port: 443,
        rawUri: uri,
        pingMs: 45,
        speedBps: 1024000,
        active: true,
        updatedBy: ADMIN_EMAIL,
        createdAt: created,
        updatedAt: created,
      })
    );
  }

  await assertSucceeds(
    admDb.collection("servers").doc("srv_outline_hidden").set({
      name: "Maintenance Node",
      region: "Netherlands",
      protocol: "SHADOWSOCKS",
      clientSource: "OUTLINE",
      host: "nl.netconnect.example",
      port: 8388,
      rawUri: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTpwYXNz@nl.netconnect.example:8388#NL",
      pingMs: -1,
      speedBps: -1,
      active: false,
      updatedBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(userDb.collection("servers").where("active", "==", true).get());
  await assertFails(userDb.collection("servers").get());
  await assertFails(userDb.collection("servers").doc("srv_outline_hidden").get());

  await assertFails(
    userDb.collection("servers").doc("srv_hiddify").update({
      pingMs: 1,
      speedBps: 9999999,
      updatedAt: pastDate(),
    })
  );
  await assertFails(userDb.collection("servers").doc("srv_hiddify").delete());

  await assertSucceeds(
    admDb.collection("servers").doc("srv_hiddify").update({
      pingMs: 29,
      speedBps: 8192000,
      updatedBy: ADMIN_EMAIL,
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(admDb.collection("servers").doc("srv_outline_hidden").delete());
});

test("User profiles: Owner isolation and Admin-only block/quota enforcement", async () => {
  const userADb = testEnv.authenticatedContext(USER_A_UID).firestore();
  const userBDb = testEnv.authenticatedContext(USER_B_UID).firestore();
  const admDb = adminContext().firestore();
  const created = pastDate(8000);

  // User cannot create self with blocked=true or non-zero quota
  await assertFails(
    userADb.collection("users").doc(USER_A_UID).set({
      userId: USER_A_UID,
      email: "alpha@example.com",
      displayName: "Alpha",
      totalBytesRx: 0,
      totalBytesTx: 0,
      blocked: true,
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    userADb.collection("users").doc(USER_A_UID).set({
      userId: USER_A_UID,
      email: "alpha@example.com",
      displayName: "Alpha",
      totalBytesRx: 0,
      totalBytesTx: 0,
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // User A can update own traffic counters
  await assertSucceeds(
    userADb.collection("users").doc(USER_A_UID).update({
      totalBytesRx: 1048576,
      totalBytesTx: 262144,
      lastConnectedServer: "Frankfurt Core",
      lastActiveAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Admin can block user and set quota
  await assertSucceeds(
    admDb.collection("users").doc(USER_A_UID).update({
      blocked: true,
      blockReason: "Abuse",
      trafficLimitMb: 5120,
      updatedAt: pastDate(),
    })
  );

  // Blocked user CANNOT unblock themselves or increase their own quota
  await assertFails(
    userADb.collection("users").doc(USER_A_UID).update({
      blocked: false,
      updatedAt: pastDate(),
    })
  );
  await assertFails(
    userADb.collection("users").doc(USER_A_UID).update({
      trafficLimitMb: 999999,
      updatedAt: pastDate(),
    })
  );

  // User B cannot read or modify User A
  await assertFails(userBDb.collection("users").doc(USER_A_UID).get());
  await assertFails(userBDb.collection("users").get());
  await assertSucceeds(admDb.collection("users").get());
});

test("AppConfig (Theme Creator, PS5 theme, network params, OTA v0->v1), Broadcasts, and Audit Logs enforce Admin-only writes", async () => {
  const admDb = adminContext().firestore();
  const userDb = testEnv.authenticatedContext(USER_A_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    admDb.collection("app_config").doc("global").set({
      themePreset: "PS5_DUALSENSE",
      accentHex: "#00F0FF",
      secondaryHex: "#FF2A85",
      buttonStyle: "NEON_OUTLINE",
      cardCornerDp: 18,
      customBgHex: "#070914",
      customSurfaceHex: "#11162B",
      customButtonHex: "#FF2A85",
      glowEnabled: true,
      glowStyle: "NEON_EDGE",
      glowIntensity: 0.85,
      glowColorHex: "#00F0FF",
      enableAmbientParticles: true,
      activeCustomThemeId: "",
      defaultProtocol: "WIREGUARD",
      maintenanceMode: false,
      maintenanceMessage: "Технические работы",
      dnsServer: "8.8.8.8",
      tunMtu: 1400,
      bypassLan: true,
      blockIpv6: true,
      allowUserPing: true,
      otaVersion: 0,
      otaVersionName: "1.0.0",
      otaNotes: "",
      otaMandatory: false,
      otaForceRestart: true,
      otaDownloadUrl: "",
      updatedBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    admDb.collection("app_config").doc("global").update({
      themePreset: "DYNAMIC_ISLAND",
      buttonStyle: "LIQUID_GLASS",
      cardCornerDp: 24,
      glowStyle: "DUALSENSE_SWEEP",
      glowIntensity: 0.72,
      activeCustomThemeId: "theme_neon_01",
      otaVersion: 1,
      otaVersionName: "1.0.1",
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(userDb.collection("app_config").doc("global").get());
  await assertFails(userDb.collection("app_config").get());
  await assertFails(
    userDb.collection("app_config").doc("global").update({
      otaVersion: 999,
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(
    admDb.collection("broadcasts").doc("b_1").set({
      title: "Новый сервер",
      message: "Добавлен узел Trojan",
      priority: "INFO",
      active: true,
      senderEmail: ADMIN_EMAIL,
      createdAt: created,
    })
  );
  await assertSucceeds(userDb.collection("broadcasts").where("active", "==", true).get());

  await assertSucceeds(
    admDb.collection("audit_logs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      action: "OTA_PUBLISH",
      target: "app_config/global",
      details: "Published OTA v3",
      createdAt: created,
    })
  );
  await assertSucceeds(admDb.collection("audit_logs").get());
  await assertFails(userDb.collection("audit_logs").get());
  await assertFails(admDb.collection("audit_logs").doc("log_1").update({ details: "Tampered" }));
  await assertFails(admDb.collection("audit_logs").doc("log_1").delete());
});

test("Active sessions: user owns own session, admin monitors and can terminate all", async () => {
  const userADb = testEnv.authenticatedContext(USER_A_UID).firestore();
  const userBDb = testEnv.authenticatedContext(USER_B_UID).firestore();
  const admDb = adminContext().firestore();
  const started = pastDate(5000);

  await assertSucceeds(
    userADb.collection("active_sessions").doc("sess_a").set({
      userId: USER_A_UID,
      userEmail: "alpha@example.com",
      serverId: "srv_trojan",
      serverName: "Trojan Core",
      protocol: "TROJAN",
      status: "CONNECTED",
      rxBytesPerSec: 125000,
      txBytesPerSec: 32000,
      sessionBytesRx: 500000,
      sessionBytesTx: 120000,
      startedAt: started,
      updatedAt: started,
    })
  );

  await assertSucceeds(
    userADb.collection("active_sessions").where("userId", "==", USER_A_UID).get()
  );
  await assertFails(userBDb.collection("active_sessions").get());
  await assertFails(userBDb.collection("active_sessions").doc("sess_a").get());
  await assertSucceeds(admDb.collection("active_sessions").get());
  await assertSucceeds(
    admDb.collection("active_sessions").doc("sess_a").update({
      status: "DISCONNECTED",
      rxBytesPerSec: 0,
      txBytesPerSec: 0,
      updatedAt: pastDate(),
    })
  );
});

test("CustomThemes library: Admin CRUD with glow/palette validation; non-admin denied", async () => {
  const admDb = adminContext().firestore();
  const userDb = testEnv.authenticatedContext(USER_A_UID).firestore();
  const created = pastDate(4000);

  await assertSucceeds(
    admDb.collection("custom_themes").doc("theme_cyber_1").set({
      name: "Мой Кибер Неон",
      basePreset: "PS5_DUALSENSE",
      buttonStyle: "PS5_DIODE",
      cardCornerDp: 20,
      primaryHex: "#00F0FF",
      secondaryHex: "#FF2A85",
      buttonHex: "#FF2A85",
      backgroundHex: "#070914",
      surfaceHex: "#11162B",
      glowEnabled: true,
      glowStyle: "DUALSENSE_SWEEP",
      glowIntensity: 0.9,
      glowColorHex: "#00F0FF",
      enableAmbientParticles: true,
      createdBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range glowIntensity (> 1.0)
  await assertFails(
    admDb.collection("custom_themes").doc("theme_bad_glow").set({
      name: "Bad Glow",
      basePreset: "LOGO_SLATE",
      buttonStyle: "ROUNDED",
      cardCornerDp: 20,
      primaryHex: "#38BDF8",
      secondaryHex: "#4CC9FF",
      glowEnabled: true,
      glowStyle: "PULSE_RADIAL",
      glowIntensity: 1.5,
      createdBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field
  await assertFails(
    admDb.collection("custom_themes").doc("theme_ghost").set({
      name: "Ghost Field",
      basePreset: "LOGO_SLATE",
      buttonStyle: "ROUNDED",
      cardCornerDp: 20,
      primaryHex: "#38BDF8",
      glowEnabled: true,
      glowStyle: "NONE",
      glowIntensity: 0.5,
      ghostField: "hack",
      createdBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin can list, update (preserving createdAt), and delete
  await assertSucceeds(admDb.collection("custom_themes").get());
  await assertSucceeds(
    admDb.collection("custom_themes").doc("theme_cyber_1").update({
      name: "Мой Кибер Неон v2",
      basePreset: "SIMPLE_BUTTON_SERVER",
      glowIntensity: 0.75,
      glowStyle: "PULSE_RADIAL",
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    admDb.collection("app_config").doc("global").set({
      themePreset: "GTA_6",
      accentHex: "#FF4DCA",
      buttonStyle: "LIQUID_GLASS",
      defaultProtocol: "ALL",
      maintenanceMode: false,
      maintenanceMessage: "OK",
      updatedBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    admDb.collection("app_config").doc("global").update({
      themePreset: "IOS_LIQUID_GLASS",
      accentHex: "#38BDF8",
      buttonStyle: "LIQUID_GLASS",
      updatedAt: pastDate(),
    })
  );

  // Regular user cannot read, write, or delete custom_themes
  await assertFails(userDb.collection("custom_themes").get());
  await assertFails(userDb.collection("custom_themes").doc("theme_cyber_1").get());
  await assertFails(
    userDb.collection("custom_themes").doc("theme_user").set({
      name: "User Theme",
      basePreset: "LOGO_SLATE",
      buttonStyle: "ROUNDED",
      cardCornerDp: 20,
      primaryHex: "#38BDF8",
      glowEnabled: true,
      glowStyle: "SOFT_AMBIENT",
      glowIntensity: 0.5,
      createdBy: "alpha@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(userDb.collection("custom_themes").doc("theme_cyber_1").delete());

  await assertSucceeds(admDb.collection("custom_themes").doc("theme_cyber_1").delete());
});

test("ThemePacks & AppConfig icon/pack/OTA minVersion: signed-in users can read, admins can CRUD", async () => {
  const admDb = adminContext().firestore();
  const userDb = testEnv.authenticatedContext(USER_A_UID).firestore();
  const created = pastDate(3000);

  await assertSucceeds(
    admDb.collection("theme_packs").doc("pack_easter").set({
      title: "Пасха",
      queryPrompt: "Пасха",
      bgImageBase64: "dGVzdA==",
      accentHex: "#F5C451",
      secondaryHex: "#C084FC",
      basePreset: "IOS_LIQUID_GLASS",
      buttonStyle: "LIQUID_GLASS",
      iconStyle: "EASTER",
      musicMode: "GTA6_DEFAULT",
      musicTitle: "GTA VI Track",
      createdBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(userDb.collection("theme_packs").get());
  await assertSucceeds(userDb.collection("theme_packs").doc("pack_easter").get());

  await assertFails(
    userDb.collection("theme_packs").doc("pack_user_evil").set({
      title: "Hack",
      accentHex: "#FFFFFF",
      basePreset: "GTA_6",
      buttonStyle: "LIQUID_GLASS",
      createdBy: "alpha@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(userDb.collection("theme_packs").doc("pack_easter").delete());

  await assertSucceeds(
    admDb.collection("app_config").doc("global").set({
      themePreset: "GTA_6",
      accentHex: "#FF4DCA",
      activeThemePackId: "pack_easter",
      appIconStyle: "EASTER",
      otaVersion: 2,
      otaMinVersion: 0,
      otaMandatory: true,
      otaForceRestart: true,
      defaultProtocol: "ALL",
      maintenanceMode: false,
      maintenanceMessage: "OK",
      updatedBy: ADMIN_EMAIL,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(admDb.collection("theme_packs").doc("pack_easter").delete());
});

