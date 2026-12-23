import { describe, it, before, after, beforeEach } from 'node:test';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from '@firebase/rules-unit-testing';
import {
  doc,
  collection,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
} from 'firebase/firestore';

const PROJECT_ID = 'dietaryops-rules-test';
const RULES_PATH = resolve(import.meta.dirname, '..', 'firestore.rules');

const COMPANY_A = 'COMPA';
const COMPANY_B = 'COMPB';

const ACTIVE_DEVICE_A_UID = 'device-a-active';
const INACTIVE_DEVICE_A_UID = 'device-a-inactive';
const SCOPED_ADMIN_A_UID = 'admin-a';
const GLOBAL_ADMIN_UID = 'global-admin';
const PORTAL_ADMIN_A_UID = 'portal-admin-a';
const PORTAL_ADMIN_NONE_UID = 'portal-admin-none';

/** @type {import('@firebase/rules-unit-testing').RulesTestEnvironment} */
let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: readFileSync(RULES_PATH, 'utf8'),
    },
  });
});

after(async () => {
  await testEnv?.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();

    // Seed company A & B profiles
    await setDoc(doc(db, 'companies', COMPANY_A), { name: 'Company A', code: COMPANY_A, active: true });
    await setDoc(doc(db, 'companies', COMPANY_B), { name: 'Company B', code: COMPANY_B, active: true });

    // Seed staff docs (employeeId-keyed for dock lookups, UID-keyed for scoped admin auth)
    await setDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL01'), {
      employeeId: 'TL01',
      displayName: 'Terry Little',
      role: 'RECEIVER',
      active: true,
    });
    await setDoc(doc(db, 'companies', COMPANY_A, 'users', SCOPED_ADMIN_A_UID), {
      employeeId: 'AD01',
      displayName: 'Company A Admin',
      role: 'ADMIN',
      active: true,
    });
    await setDoc(doc(db, 'companies', COMPANY_B, 'users', 'B01'), {
      employeeId: 'B01',
      displayName: 'Company B Staff',
      role: 'RECEIVER',
      active: true,
    });

    // Seed dock devices
    await setDoc(doc(db, 'companies', COMPANY_A, 'devices', ACTIVE_DEVICE_A_UID), {
      active: true,
      label: 'Dock Tablet A1',
    });
    await setDoc(doc(db, 'companies', COMPANY_A, 'devices', INACTIVE_DEVICE_A_UID), {
      active: false,
      label: 'Decommissioned Tablet A2',
    });

    // Seed catalog & scan logs
    await setDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-1'), { name: 'Milk', syscoUpc: '111' });
    await setDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-1'), { itemName: 'Milk', syscoUpc: '111' });
    await setDoc(doc(db, 'companies', COMPANY_B, 'catalog', 'item-b'), { name: 'Bread', syscoUpc: '222' });
    await setDoc(doc(db, 'companies', COMPANY_B, 'scan_logs', 'scan-b'), { itemName: 'Bread', syscoUpc: '222' });

    // Seed legacy root collections
    await setDoc(doc(db, 'catalog', 'legacy-item'), { name: 'Legacy' });
    await setDoc(doc(db, 'scan_logs', 'legacy-scan'), { itemName: 'Legacy' });

    // Seed global admin
    await setDoc(doc(db, 'admins', GLOBAL_ADMIN_UID), { role: 'SUPER_ADMIN', active: true, companyCodes: ['*'] });
    await setDoc(doc(db, 'admins', PORTAL_ADMIN_A_UID), { role: 'ADMIN', active: true, companyCodes: [COMPANY_A] });
    await setDoc(doc(db, 'admins', PORTAL_ADMIN_NONE_UID), { role: 'ADMIN', active: true, companyCodes: [] });
  });
});

describe('Firestore security rules', () => {
  it('denies unauthenticated reads and writes everywhere', async () => {
    const db = testEnv.unauthenticatedContext().firestore();

    await assertFails(getDoc(doc(db, 'catalog', 'legacy-item')));
    await assertFails(setDoc(doc(db, 'catalog', 'new'), { name: 'X' }));
    await assertFails(getDoc(doc(db, 'scan_logs', 'legacy-scan')));
    await assertFails(setDoc(doc(db, 'scan_logs', 'new'), { name: 'X' }));
    await assertFails(getDoc(doc(db, 'admins', GLOBAL_ADMIN_UID)));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A)));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL01')));
    await assertFails(getDocs(collection(db, 'companies', COMPANY_A, 'users')));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'devices', ACTIVE_DEVICE_A_UID)));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-1')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-2'), { name: 'Eggs' }));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-1')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'floor_notes', 'n1'), { text: 'hi' }));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'error_logs', 'e1'), { msg: 'err' }));
  });

  it('denies legacy root /catalog and /scan_logs even for authenticated users', async () => {
    const contexts = [
      testEnv.authenticatedContext(ACTIVE_DEVICE_A_UID),
      testEnv.authenticatedContext(SCOPED_ADMIN_A_UID),
      testEnv.authenticatedContext(GLOBAL_ADMIN_UID),
    ];

    for (const ctx of contexts) {
      const db = ctx.firestore();
      await assertFails(getDoc(doc(db, 'catalog', 'legacy-item')));
      await assertFails(getDocs(collection(db, 'catalog')));
      await assertFails(setDoc(doc(db, 'catalog', 'x'), { name: 'Denied' }));
      await assertFails(getDoc(doc(db, 'scan_logs', 'legacy-scan')));
      await assertFails(getDocs(collection(db, 'scan_logs')));
      await assertFails(setDoc(doc(db, 'scan_logs', 'x'), { itemName: 'Denied' }));
    }
  });

  it('scopes active registered device in company A appropriately', async () => {
    const db = testEnv.authenticatedContext(ACTIVE_DEVICE_A_UID).firestore();

    // Allowed in company A
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A)));
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'devices', ACTIVE_DEVICE_A_UID)));
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL01')));
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-1')));
    await assertSucceeds(setDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-2'), { name: 'Eggs' }));
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-1')));
    await assertSucceeds(setDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-2'), { itemName: 'Eggs' }));
    await assertSucceeds(setDoc(doc(db, 'companies', COMPANY_A, 'floor_notes', 'note-1'), { text: 'Low milk' }));
    await assertSucceeds(setDoc(doc(db, 'companies', COMPANY_A, 'error_logs', 'err-1'), { msg: 'Scan timeout' }));

    // Denied in company A
    await assertFails(getDocs(collection(db, 'companies', COMPANY_A, 'users')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL02'), { active: true }));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'devices', 'new-dev'), { active: true }));
    await assertFails(updateDoc(doc(db, 'companies', COMPANY_A, 'devices', ACTIVE_DEVICE_A_UID), { active: true }));
    await assertFails(getDocs(collection(db, 'companies', COMPANY_A, 'devices')));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'floor_notes', 'note-1')));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'error_logs', 'err-1')));

    // Denied across tenant boundary (company B)
    await assertFails(getDoc(doc(db, 'companies', COMPANY_B)));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_B, 'users', 'B01')));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_B, 'catalog', 'item-b')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_B, 'catalog', 'x'), { name: 'Nope' }));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_B, 'scan_logs', 'scan-b')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_B, 'floor_notes', 'n'), { text: 'Nope' }));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_B, 'error_logs', 'e'), { msg: 'Nope' }));
  });

  it('denies inactive device everywhere except reading its own device doc', async () => {
    const db = testEnv.authenticatedContext(INACTIVE_DEVICE_A_UID).firestore();

    // Allowed: reading its own device doc
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'devices', INACTIVE_DEVICE_A_UID)));

    // Denied: everything else
    await assertFails(updateDoc(doc(db, 'companies', COMPANY_A, 'devices', INACTIVE_DEVICE_A_UID), { active: true }));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'devices', ACTIVE_DEVICE_A_UID)));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A)));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL01')));
    await assertFails(getDocs(collection(db, 'companies', COMPANY_A, 'users')));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-1')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-3'), { name: 'No' }));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-1')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-3'), { itemName: 'No' }));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'floor_notes', 'n2'), { text: 'No' }));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_A, 'error_logs', 'e2'), { msg: 'No' }));
  });

  it('allows scoped admin to list/write users and devices in their own company only', async () => {
    const db = testEnv.authenticatedContext(SCOPED_ADMIN_A_UID).firestore();

    // Allowed in company A
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A)));
    await assertSucceeds(getDocs(collection(db, 'companies', COMPANY_A, 'users')));
    await assertSucceeds(setDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL02'), {
      employeeId: 'TL02',
      role: 'RECEIVER',
      active: true,
    }));
    await assertSucceeds(deleteDoc(doc(db, 'companies', COMPANY_A, 'users', 'TL02')));
    await assertSucceeds(getDocs(collection(db, 'companies', COMPANY_A, 'devices')));
    await assertSucceeds(setDoc(doc(db, 'companies', COMPANY_A, 'devices', 'dev-new'), {
      active: true,
      label: 'Dock Tablet A3',
    }));
    await assertSucceeds(updateDoc(doc(db, 'companies', COMPANY_A, 'devices', INACTIVE_DEVICE_A_UID), {
      active: true,
    }));
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'catalog', 'item-1')));
    await assertSucceeds(getDoc(doc(db, 'companies', COMPANY_A, 'scan_logs', 'scan-1')));

    // Denied in company B
    await assertFails(getDocs(collection(db, 'companies', COMPANY_B, 'users')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_B, 'users', 'X01'), { active: true }));
    await assertFails(getDocs(collection(db, 'companies', COMPANY_B, 'devices')));
    await assertFails(setDoc(doc(db, 'companies', COMPANY_B, 'devices', 'dev-b'), { active: true }));
    await assertFails(getDoc(doc(db, 'companies', COMPANY_B, 'catalog', 'item-b')));
  });

  it('allows doc-only global admin (no custom claims) to manage companies, users, and devices', async () => {
    const db = testEnv.authenticatedContext(GLOBAL_ADMIN_UID).firestore();

    await assertSucceeds(getDoc(doc(db, 'admins', GLOBAL_ADMIN_UID)));
    await assertSucceeds(updateDoc(doc(db, 'companies', COMPANY_A), { active: true }));
    await assertSucceeds(getDocs(collection(db, 'companies', COMPANY_A, 'users')));
    await assertSucceeds(getDocs(collection(db, 'companies', COMPANY_A, 'devices')));
    await assertSucceeds(getDocs(collection(db, 'companies', COMPANY_B, 'users')));
    await assertSucceeds(getDocs(collection(db, 'companies', COMPANY_B, 'devices')));
  });

  it('scopes portal admins by companyCodes and blocks self-promotion', async () => {
    const aDb = testEnv.authenticatedContext(PORTAL_ADMIN_A_UID).firestore();

    // Scoped to COMPA: can manage COMPA
    await assertSucceeds(getDoc(doc(aDb, 'companies', COMPANY_A)));
    await assertSucceeds(updateDoc(doc(aDb, 'companies', COMPANY_A), { active: true }));
    await assertSucceeds(getDocs(collection(aDb, 'companies', COMPANY_A, 'users')));
    await assertSucceeds(setDoc(doc(aDb, 'companies', COMPANY_A, 'users', 'TL03'), { employeeId: 'TL03', role: 'RECEIVER', active: true }));
    await assertSucceeds(getDocs(collection(aDb, 'companies', COMPANY_A, 'devices')));
    await assertSucceeds(setDoc(doc(aDb, 'companies', COMPANY_A, 'devices', 'dev-a-new'), { active: true, label: 'Dock A' }));

    // Cannot read/write COMPB
    await assertFails(getDoc(doc(aDb, 'companies', COMPANY_B)));
    await assertFails(updateDoc(doc(aDb, 'companies', COMPANY_B), { active: true }));
    await assertFails(getDocs(collection(aDb, 'companies', COMPANY_B, 'users')));
    await assertFails(setDoc(doc(aDb, 'companies', COMPANY_B, 'users', 'X02'), { active: true }));
    await assertFails(getDocs(collection(aDb, 'companies', COMPANY_B, 'devices')));
    await assertFails(setDoc(doc(aDb, 'companies', COMPANY_B, 'devices', 'dev-b-new'), { active: true }));
    await assertFails(getDoc(doc(aDb, 'companies', COMPANY_B, 'catalog', 'item-b')));

    // Cannot write /admins to self-promote
    await assertFails(setDoc(doc(aDb, 'admins', PORTAL_ADMIN_A_UID), { role: 'SUPER_ADMIN', active: true, companyCodes: ['*'] }));
    await assertFails(updateDoc(doc(aDb, 'admins', PORTAL_ADMIN_A_UID), { companyCodes: ['*'] }));

    // Empty companyCodes: denied on both companies
    const noneDb = testEnv.authenticatedContext(PORTAL_ADMIN_NONE_UID).firestore();
    await assertFails(getDoc(doc(noneDb, 'companies', COMPANY_A)));
    await assertFails(getDocs(collection(noneDb, 'companies', COMPANY_A, 'users')));
    await assertFails(setDoc(doc(noneDb, 'companies', COMPANY_A, 'users', 'X03'), { active: true }));
    await assertFails(getDoc(doc(noneDb, 'companies', COMPANY_B)));
    await assertFails(getDocs(collection(noneDb, 'companies', COMPANY_B, 'users')));
    await assertFails(setDoc(doc(noneDb, 'companies', COMPANY_B, 'users', 'X04'), { active: true }));
  });
});
