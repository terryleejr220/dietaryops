import { initializeApp, getApps } from 'firebase/app';
import { 
  getFirestore, 
  collection, 
  doc, 
  setDoc, 
  getDocs, 
  deleteDoc, 
  onSnapshot, 
  query, 
  orderBy, 
  limit, 
  Timestamp 
} from 'firebase/firestore';
import {
  getAuth,
  signInWithEmailAndPassword,
  signOut as firebaseSignOut,
  onAuthStateChanged
} from 'firebase/auth';
import type { User as FirebaseUser } from 'firebase/auth';
import type { Company, StaffUser, ScanRecord } from '../types';

const firebaseConfig = {
  apiKey: "AIzaSyC-0gtKcrKG2n7fFHr4i5ThbhmDep9614M",
  authDomain: "com-example-myapplicatio-46804.firebaseapp.com",
  databaseURL: "https://com-example-myapplicatio-46804-default-rtdb.firebaseio.com",
  projectId: "com-example-myapplicatio-46804",
  storageBucket: "com-example-myapplicatio-46804.firebasestorage.app",
  messagingSenderId: "1035289624449",
  appId: "1:1035289624449:web:ad835379f8b57025927280",
  measurementId: "G-653SK5494M"
};

const app = getApps().length === 0 ? initializeApp(firebaseConfig) : getApps()[0];
export const db = getFirestore(app);
export const auth = getAuth(app);

export { signInWithEmailAndPassword, onAuthStateChanged };
export type { FirebaseUser };

export async function signOutAdmin(): Promise<void> {
  await firebaseSignOut(auth);
}

export async function fetchCompanies(): Promise<Company[]> {
  const colRef = collection(db, 'companies');
  const snap = await getDocs(colRef);
  return snap.docs.map(d => ({ id: d.id, ...d.data() } as Company));
}

export async function saveCompany(company: Company): Promise<void> {
  const code = company.code.trim().toUpperCase();
  const docRef = doc(db, 'companies', code);
  await setDoc(docRef, {
    ...company,
    code,
    id: code,
    updatedAt: Timestamp.now()
  }, { merge: true });
}

export async function deleteCompany(companyCode: string): Promise<void> {
  const code = companyCode.trim().toUpperCase();
  await deleteDoc(doc(db, 'companies', code));
}

export async function fetchStaffUsers(companyCode: string): Promise<StaffUser[]> {
  const code = companyCode.trim().toUpperCase();
  if (!code) return [];
  const usersCol = collection(db, 'companies', code, 'users');
  const snap = await getDocs(usersCol);
  return snap.docs.map(d => ({ employeeId: d.id, ...d.data() } as StaffUser));
}

export async function saveStaffUser(companyCode: string, user: StaffUser): Promise<void> {
  const code = companyCode.trim().toUpperCase();
  const empId = user.employeeId.trim().toUpperCase();
  const userToSave = {
    ...user,
    employeeId: empId,
    companyCode: code,
    badgeToken: user.badgeToken || `TKN-${Math.floor(100000 + Math.random() * 900000)}`
  };

  const userRef = doc(db, 'companies', code, 'users', empId);
  await setDoc(userRef, {
    ...userToSave,
    updatedAt: Timestamp.now()
  }, { merge: true });
}

export async function deleteStaffUser(companyCode: string, employeeId: string): Promise<void> {
  const code = companyCode.trim().toUpperCase();
  const empId = employeeId.trim().toUpperCase();
  await deleteDoc(doc(db, 'companies', code, 'users', empId));
}

export function subscribeLiveScans(
  companyCode: string,
  onUpdate: (scans: ScanRecord[]) => void,
  onError?: (err: Error) => void
): () => void {
  const code = companyCode.trim().toUpperCase();
  if (!code) {
    onUpdate([]);
    return () => {};
  }
  try {
    const logsCol = collection(db, 'companies', code, 'scan_logs');
    const q = query(logsCol, orderBy('scanTimestamp', 'desc'), limit(50));
    return onSnapshot(q, (snapshot) => {
      const records = snapshot.docs.map(d => ({ id: d.id, ...d.data() } as ScanRecord));
      onUpdate(records);
    }, (error) => {
      console.error("Live scan subscription error:", error);
      if (onError) onError(error);
    });
  } catch (err: any) {
    if (onError) onError(err);
    return () => {};
  }
}
