import React, { createContext, useContext, useEffect, useState } from 'react';
import {
  User as FirebaseUser,
  createUserWithEmailAndPassword,
  onAuthStateChanged,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signOut,
  updateProfile,
} from 'firebase/auth';
import { doc, onSnapshot, setDoc, updateDoc } from 'firebase/firestore';
import { auth, db } from '../lib/firebase';
import { BusinessProfile } from '../types/models';
import { parseFirebaseError } from '../utils/format';

interface AuthContextValue {
  firebaseUser: FirebaseUser | null;
  profile: BusinessProfile | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string, phone: string) => Promise<void>;
  logout: () => Promise<void>;
  resetPassword: (email: string) => Promise<void>;
  updateBusinessProfile: (data: {
    businessName: string;
    ownerName: string;
    whatsappNumber: string;
  }) => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [firebaseUser, setFirebaseUser] = useState<FirebaseUser | null>(null);
  const [profile, setProfile] = useState<BusinessProfile | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let unsubDoc: (() => void) | null = null;

    const unsubAuth = onAuthStateChanged(auth, (fbUser) => {
      setFirebaseUser(fbUser);
      if (unsubDoc) {
        unsubDoc();
        unsubDoc = null;
      }

      if (!fbUser) {
        setProfile(null);
        setLoading(false);
        return;
      }

      const userRef = doc(db, 'users', fbUser.uid);
      unsubDoc = onSnapshot(
        userRef,
        (snap) => {
          const d = snap.data() || {};
          setProfile({
            uid: fbUser.uid,
            name: (d.name as string) || fbUser.displayName || 'Juragan',
            email: (d.email as string) || fbUser.email || '',
            phone: (d.phone as string) || '',
            role: (d.role as string) || 'OPERATOR',
            businessName: (d.businessName as string) || 'RESAREAN LOGAM',
            ownerName: (d.ownerName as string) || (d.name as string) || fbUser.displayName || 'Juragan',
            whatsappNumber: (d.whatsappNumber as string) || (d.phone as string) || '',
          });
          setLoading(false);
        },
        () => {
          setProfile({
            uid: fbUser.uid,
            name: fbUser.displayName || 'Juragan',
            email: fbUser.email || '',
            phone: '',
            role: 'OPERATOR',
            businessName: 'RESAREAN LOGAM',
            ownerName: fbUser.displayName || 'Juragan',
            whatsappNumber: '',
          });
          setLoading(false);
        }
      );
    });

    return () => {
      unsubAuth();
      if (unsubDoc) unsubDoc();
    };
  }, []);

  const login = async (email: string, password: string) => {
    try {
      await signInWithEmailAndPassword(auth, email.trim(), password);
    } catch (err) {
      throw new Error(parseFirebaseError(err));
    }
  };

  const register = async (name: string, email: string, password: string, phone: string) => {
    try {
      const trimmedEmail = email.trim();
      const trimmedName = name.trim();
      const trimmedPhone = phone.trim();
      const cred = await createUserWithEmailAndPassword(auth, trimmedEmail, password);
      await updateProfile(cred.user, { displayName: trimmedName }).catch(() => {});
      await setDoc(doc(db, 'users', cred.user.uid), {
        uid: cred.user.uid,
        name: trimmedName,
        email: trimmedEmail,
        phone: trimmedPhone,
        role: 'OPERATOR',
        businessName: 'RESAREAN LOGAM',
        ownerName: trimmedName,
        whatsappNumber: trimmedPhone,
      });
    } catch (err) {
      throw new Error(parseFirebaseError(err));
    }
  };

  const logout = async () => {
    await signOut(auth);
  };

  const resetPassword = async (email: string) => {
    try {
      await sendPasswordResetEmail(auth, email.trim());
    } catch (err) {
      throw new Error(parseFirebaseError(err));
    }
  };

  const updateBusinessProfile = async (data: {
    businessName: string;
    ownerName: string;
    whatsappNumber: string;
  }) => {
    if (!firebaseUser) throw new Error('User belum login');
    const userRef = doc(db, 'users', firebaseUser.uid);
    try {
      await updateDoc(userRef, {
        businessName: data.businessName.trim() || 'RESAREAN LOGAM',
        ownerName: data.ownerName.trim() || 'Juragan',
        whatsappNumber: data.whatsappNumber.trim(),
      });
    } catch {
      await setDoc(
        userRef,
        {
          uid: firebaseUser.uid,
          email: firebaseUser.email || '',
          name: data.ownerName.trim() || 'Juragan',
          role: 'OPERATOR',
          businessName: data.businessName.trim() || 'RESAREAN LOGAM',
          ownerName: data.ownerName.trim() || 'Juragan',
          whatsappNumber: data.whatsappNumber.trim(),
        },
        { merge: true }
      );
    }
  };

  return (
    <AuthContext.Provider
      value={{
        firebaseUser,
        profile,
        loading,
        login,
        register,
        logout,
        resetPassword,
        updateBusinessProfile,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
