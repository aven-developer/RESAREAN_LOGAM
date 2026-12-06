import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import {
  collection,
  deleteDoc,
  doc,
  getDocs,
  getDocsFromServer,
  onSnapshot,
  setDoc,
} from 'firebase/firestore';
import { db } from '../lib/firebase';
import {
  Expense,
  MaterialPrice,
  PaymentMethod,
  ScrapItem,
  Supplier,
  TransactionItem,
  TransactionRecord,
  TransactionType,
  TransactionWithItems,
} from '../types/models';
import {
  generateId,
  generateReceiptNumber,
  mapMaterialToCategory,
  toEpochMillis,
} from '../utils/format';
import { useAuth } from './AuthContext';

export interface CreateTxCartItem {
  material: MaterialPrice;
  weight: number;
  pricePerKg: number;
  subtotal: number;
  isCustom: boolean;
}

export interface CreateTxInput {
  type: TransactionType;
  paymentMethod: PaymentMethod;
  supplierId: string;
  supplierName: string;
  items: CreateTxCartItem[];
  notes: string;
}

interface DataContextValue {
  transactions: TransactionWithItems[];
  suppliers: Supplier[];
  materials: MaterialPrice[];
  activeMaterials: MaterialPrice[];
  inactiveMaterials: MaterialPrice[];
  scrapItems: ScrapItem[];
  inventoryRows: ScrapItem[];
  missingInventoryMaterials: ScrapItem[];
  stockByMaterialName: Map<string, number>;
  expenses: Expense[];
  syncLoading: boolean;
  syncError: string | null;
  lastSyncedAt: number | null;
  createTransaction: (input: CreateTxInput) => Promise<TransactionWithItems>;
  deleteTransaction: (txWithItems: TransactionWithItems) => Promise<void>;
  saveMaterial: (data: { id?: string; name: string; unit: string; currentPrice: number; isActive?: boolean }) => Promise<void>;
  deleteMaterial: (material: MaterialPrice) => Promise<'soft' | 'hard'>;
  seedDefaultMaterials: () => Promise<number>;
  importMaterialsFromInventory: () => Promise<number>;
  saveSupplier: (data: { id?: string; name: string; phone: string; address: string }) => Promise<Supplier>;
  deleteSupplier: (supplierId: string) => Promise<void>;
  addExpense: (data: { category: string; amount: number; description: string; date: number }) => Promise<void>;
  deleteExpense: (expenseId: string) => Promise<void>;
  recalculateAndSyncStock: () => Promise<void>;
  saveInventoryItem: (data: {
    id?: string;
    name: string;
    category: string;
    stockKg: number;
    pricePerKg: number;
    description: string;
  }) => Promise<void>;
  deleteInventoryItem: (itemId: string) => Promise<void>;
  testFirestoreConnection: () => Promise<string>;
  refreshFromServer: () => Promise<void>;
  legacyRootCount: number;
  importLegacyRootData: () => Promise<number>;
}

const STANDARD_MATERIALS = [
  { id: 'mat_super', name: 'Besi Super', unit: 'kg', currentPrice: 6500 },
  { id: 'mat_campur', name: 'Besi Campur', unit: 'kg', currentPrice: 5000 },
  { id: 'mat_kuningan', name: 'Kuningan', unit: 'kg', currentPrice: 65000 },
  { id: 'mat_tembaga', name: 'Tembaga', unit: 'kg', currentPrice: 105000 },
  { id: 'mat_almunium', name: 'Aluminium', unit: 'kg', currentPrice: 18000 },
] as const;

function resolveStandardMaterial(name: string) {
  const lower = name.trim().toLowerCase();
  return STANDARD_MATERIALS.find((m) => m.name.toLowerCase() === lower);
}

const DataContext = createContext<DataContextValue | null>(null);

export const DataProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { firebaseUser } = useAuth();
  const uid = firebaseUser?.uid ?? null;

  const [transactions, setTransactions] = useState<TransactionWithItems[]>([]);
  const [rawSuppliers, setRawSuppliers] = useState<Supplier[]>([]);
  const [materials, setMaterials] = useState<MaterialPrice[]>([]);
  const [scrapItems, setScrapItems] = useState<ScrapItem[]>([]);
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [syncLoading, setSyncLoading] = useState(false);
  const [syncError, setSyncError] = useState<string | null>(null);
  const [lastSyncedAt, setLastSyncedAt] = useState<number | null>(null);
  const [legacyRootCount, setLegacyRootCount] = useState(0);

  useEffect(() => {
    if (!uid) {
      setTransactions([]);
      setRawSuppliers([]);
      setMaterials([]);
      setScrapItems([]);
      setExpenses([]);
      setSyncLoading(false);
      setSyncError(null);
      return;
    }

    setSyncLoading(true);
    setSyncError(null);
    let pendingInitial = 5;
    const markReady = () => {
      pendingInitial = Math.max(0, pendingInitial - 1);
      if (pendingInitial === 0) setSyncLoading(false);
      setLastSyncedAt(Date.now());
    };

    const userDocRef = doc(db, 'users', uid);

    // Hitung jumlah koleksi lama di root (jika ada) tanpa mencampurnya ke riwayat akun
    Promise.allSettled([
      getDocs(collection(db, 'transactions')),
      getDocs(collection(db, 'material_prices')),
      getDocs(collection(db, 'suppliers')),
    ]).then((results) => {
      const total = results.reduce(
        (sum, r) => sum + (r.status === 'fulfilled' ? r.value.size : 0),
        0
      );
      setLegacyRootCount(total);
    });

    const parseTxSnapshot = (
      snapshot: import('firebase/firestore').QuerySnapshot
    ): TransactionWithItems[] => {
      const list: TransactionWithItems[] = [];
      snapshot.forEach((docSnap) => {
        const data = docSnap.data();
        const txMap = (data.transaction || data) as Record<string, unknown>;
        if (!txMap) return;
        const txId = String(txMap.id ?? docSnap.id);
        const tx: TransactionRecord = {
          id: txId,
          supplierId: String(txMap.supplierId ?? ''),
          type: txMap.type === 'SALE' ? 'SALE' : 'PURCHASE',
          receiptNumber: String(txMap.receiptNumber ?? ''),
          date: toEpochMillis(txMap.date, 0),
          totalWeight: Number(txMap.totalWeight ?? 0),
          totalPrice: Number(txMap.totalPrice ?? 0),
          notes: txMap.notes ? String(txMap.notes) : '',
          paymentMethod: String(txMap.paymentMethod ?? 'TUNAI'),
          createdAt: toEpochMillis(txMap.createdAt, Date.now()),
          photoPath: txMap.photoPath ? String(txMap.photoPath) : '',
        };
        const rawItems = Array.isArray(data.items) ? data.items : [];
        const items: TransactionItem[] = rawItems.map((m: Record<string, unknown>) => ({
          id: String(m.id ?? generateId()),
          transactionId: String(m.transactionId ?? txId),
          materialId: String(m.materialId ?? ''),
          weight: Number(m.weight ?? 0),
          pricePerKg: Number(m.pricePerKg ?? 0),
          subtotal: Number(m.subtotal ?? 0),
        }));
        list.push({ transaction: tx, items });
      });
      return list.sort((a, b) => b.transaction.date - a.transaction.date);
    };

    const unsubTx = onSnapshot(
      collection(userDocRef, 'transactions'),
      (snapshot) => {
        setTransactions(parseTxSnapshot(snapshot));
        setSyncError(null);
        markReady();
      },
      (err) => {
        setSyncError(err.message);
        markReady();
      }
    );

    const parseSupplierSnapshot = (
      snapshot: import('firebase/firestore').QuerySnapshot
    ): Supplier[] => {
      const list: Supplier[] = [];
      snapshot.forEach((docSnap) => {
        const d = docSnap.data();
        list.push({
          id: String(d.id ?? docSnap.id),
          name: String(d.name ?? ''),
          phone: String(d.phone ?? ''),
          address: String(d.address ?? ''),
          totalTransactions: Number(d.totalTransactions ?? 0),
          totalValue: Number(d.totalValue ?? 0),
          createdAt: toEpochMillis(d.createdAt, Date.now()),
        });
      });
      return list.sort((a, b) => a.name.localeCompare(b.name, 'id'));
    };

    const unsubSuppliers = onSnapshot(
      collection(userDocRef, 'suppliers'),
      (snapshot) => {
        setRawSuppliers(parseSupplierSnapshot(snapshot));
        setSyncError(null);
        markReady();
      },
      (err) => {
        setSyncError(err.message);
        markReady();
      }
    );

    const parseMaterialSnapshot = (
      snapshot: import('firebase/firestore').QuerySnapshot
    ): MaterialPrice[] => {
      const list: MaterialPrice[] = [];
      snapshot.forEach((docSnap) => {
        const d = docSnap.data();
        const rawActive = d.isActive !== undefined ? d.isActive : d.active;
        const isActive =
          rawActive !== false &&
          rawActive !== 0 &&
          String(rawActive).toLowerCase() !== 'false';
        list.push({
          id: String(d.id ?? docSnap.id),
          name: String(d.name ?? ''),
          unit: String(d.unit ?? 'KG'),
          currentPrice: Number(d.currentPrice ?? 0),
          updatedAt: toEpochMillis(d.updatedAt, Date.now()),
          isActive,
        });
      });
      return list.sort((a, b) => a.name.localeCompare(b.name, 'id'));
    };

    const unsubMaterials = onSnapshot(
      collection(userDocRef, 'material_prices'),
      (snapshot) => {
        setMaterials(parseMaterialSnapshot(snapshot));
        setSyncError(null);
        markReady();
      },
      (err) => {
        setSyncError(err.message);
        markReady();
      }
    );

    const parseExpenseSnapshot = (
      snapshot: import('firebase/firestore').QuerySnapshot
    ): Expense[] => {
      const list: Expense[] = [];
      snapshot.forEach((docSnap) => {
        const d = docSnap.data();
        list.push({
          id: String(d.id ?? docSnap.id),
          category: String(d.category ?? 'Lainnya'),
          amount: Number(d.amount ?? 0),
          description: d.description ? String(d.description) : '',
          date: toEpochMillis(d.date, Date.now()),
          createdAt: toEpochMillis(d.createdAt, Date.now()),
        });
      });
      return list.sort((a, b) => b.date - a.date);
    };

    const unsubExpenses = onSnapshot(
      collection(userDocRef, 'expenses'),
      (snapshot) => {
        setExpenses(parseExpenseSnapshot(snapshot));
        setSyncError(null);
        markReady();
      },
      (err) => {
        setSyncError(err.message);
        markReady();
      }
    );

    const parseScrapSnapshot = (
      snapshot: import('firebase/firestore').QuerySnapshot
    ): ScrapItem[] => {
      const list: ScrapItem[] = [];
      snapshot.forEach((docSnap) => {
        const d = docSnap.data();
        list.push({
          id: String(d.id ?? docSnap.id),
          name: String(d.name ?? ''),
          category: String(d.category ?? 'LAINNYA'),
          weightKg: Number(d.weightKg ?? 0),
          pricePerKg: Number(d.pricePerKg ?? 0),
          stockKg: Number(d.stockKg ?? 0),
          imageUrl: d.imageUrl ? String(d.imageUrl) : '',
          description: d.description ? String(d.description) : '',
          warehouseId: String(d.warehouseId ?? 'warehouse_main_01'),
          createdAt: toEpochMillis(d.createdAt, Date.now()),
          updatedAt: toEpochMillis(d.updatedAt, Date.now()),
        });
      });
      return list.sort((a, b) => a.name.localeCompare(b.name, 'id'));
    };

    const unsubScrapItems = onSnapshot(
      collection(userDocRef, 'scrap_items'),
      (snapshot) => {
        setScrapItems(parseScrapSnapshot(snapshot));
        setSyncError(null);
        markReady();
      },
      (err) => {
        setSyncError(err.message);
        markReady();
      }
    );

    const onWindowFocus = () => {
      Promise.all([
        getDocsFromServer(collection(userDocRef, 'transactions')),
        getDocsFromServer(collection(userDocRef, 'suppliers')),
        getDocsFromServer(collection(userDocRef, 'material_prices')),
        getDocsFromServer(collection(userDocRef, 'expenses')),
        getDocsFromServer(collection(userDocRef, 'scrap_items')),
      ])
        .then(([txS, supS, matS, expS, scrS]) => {
          setTransactions(parseTxSnapshot(txS));
          setRawSuppliers(parseSupplierSnapshot(supS));
          setMaterials(parseMaterialSnapshot(matS));
          setExpenses(parseExpenseSnapshot(expS));
          setScrapItems(parseScrapSnapshot(scrS));
          setSyncError(null);
          setLastSyncedAt(Date.now());
        })
        .catch(() => {});
    };
    window.addEventListener('focus', onWindowFocus);

    return () => {
      window.removeEventListener('focus', onWindowFocus);
      unsubTx();
      unsubSuppliers();
      unsubMaterials();
      unsubExpenses();
      unsubScrapItems();
    };
  }, [uid]);

  const suppliers = useMemo(() => {
    const statsById = new Map<string, { count: number; value: number }>();
    for (const twi of transactions) {
      const sid = twi.transaction.supplierId;
      if (!sid) continue;
      const prev = statsById.get(sid) || { count: 0, value: 0 };
      statsById.set(sid, {
        count: prev.count + 1,
        value: prev.value + twi.transaction.totalPrice,
      });
    }
    return rawSuppliers.map((s) => {
      const st = statsById.get(s.id);
      return {
        ...s,
        totalTransactions: st ? st.count : 0,
        totalValue: st ? st.value : 0,
      };
    });
  }, [rawSuppliers, transactions]);

  const missingInventoryMaterials = useMemo(() => {
    const existingNames = new Set(
      materials.map((m) => m.name.trim().toLowerCase())
    );
    return scrapItems.filter((si) => {
      const key = si.name.trim().toLowerCase();
      return key && key !== 'lainnya' && !existingNames.has(key);
    });
  }, [materials, scrapItems]);

  const activeMaterials = useMemo(() => {
    const base = materials.filter(
      (m) => m.isActive && m.name.trim().toLowerCase() !== 'lainnya'
    );
    const derived: MaterialPrice[] = missingInventoryMaterials.map((si) => {
      const std = resolveStandardMaterial(si.name);
      return {
        id: std?.id || si.id,
        name: si.name.trim(),
        unit: 'kg',
        currentPrice: Math.round(si.pricePerKg || std?.currentPrice || 0),
        updatedAt: si.updatedAt || Date.now(),
        isActive: true,
      };
    });
    return [...base, ...derived].sort((a, b) => a.name.localeCompare(b.name, 'id'));
  }, [materials, missingInventoryMaterials]);

  const inactiveMaterials = useMemo(
    () =>
      materials.filter(
        (m) => !m.isActive && m.name.trim().toLowerCase() !== 'lainnya'
      ),
    [materials]
  );

  /**
   * Hitung stok secara konsisten dengan ScrapItemDao.recalculateAllStock() di Android:
   * - Mencocokkan materialId dengan material_prices maupun ID standar bawaan Android
   * - PURCHASE menambah stok (+), SALE mengurangi stok (-)
   */
  const { stockByMaterialName, inventoryRows } = useMemo(() => {
    const STANDARD_ID_TO_NAME: Record<string, string> = {
      mat_super: 'besi super',
      mat_campur: 'besi campur',
      mat_kuningan: 'kuningan',
      mat_tembaga: 'tembaga',
      mat_almunium: 'aluminium',
    };

    const materialById = new Map<string, MaterialPrice>();
    materials.forEach((m) => materialById.set(m.id, m));

    const netStockByName = new Map<string, number>();
    for (const twi of transactions) {
      const sign = twi.transaction.type === 'SALE' ? -1 : 1;
      for (const item of twi.items) {
        const mat = materialById.get(item.materialId);
        const key = mat
          ? mat.name.trim().toLowerCase()
          : STANDARD_ID_TO_NAME[item.materialId];
        if (!key) continue;
        netStockByName.set(key, (netStockByName.get(key) ?? 0) + sign * item.weight);
      }
    }

    const scrapByName = new Map<string, ScrapItem>();
    scrapItems.forEach((si) => {
      scrapByName.set(si.name.trim().toLowerCase(), si);
    });

    const rows: ScrapItem[] = activeMaterials.map((mat) => {
      const key = mat.name.trim().toLowerCase();
      const existing = scrapByName.get(key);
      const computedStock = netStockByName.has(key)
        ? netStockByName.get(key)!
        : existing?.stockKg ?? 0;
      return {
        id: existing?.id ?? `item_${mat.id}`,
        name: mat.name.trim(),
        category: existing?.category || mapMaterialToCategory(mat.name),
        weightKg: existing?.weightKg ?? 0,
        pricePerKg: mat.currentPrice || existing?.pricePerKg || 0,
        stockKg: computedStock,
        imageUrl: existing?.imageUrl ?? '',
        description: existing?.description || 'Material standar',
        warehouseId: existing?.warehouseId || 'warehouse_main_01',
        createdAt: existing?.createdAt ?? mat.updatedAt,
        updatedAt: existing?.updatedAt ?? mat.updatedAt,
      };
    });

    for (const extra of missingInventoryMaterials) {
      const key = extra.name.trim().toLowerCase();
      const computedStock = netStockByName.has(key)
        ? netStockByName.get(key)!
        : extra.stockKg;
      rows.push({
        ...extra,
        stockKg: computedStock,
      });
    }
    rows.sort((a, b) => a.name.localeCompare(b.name, 'id'));

    const finalStockMap = new Map<string, number>();
    rows.forEach((r) => {
      finalStockMap.set(r.name.trim().toLowerCase(), r.stockKg);
    });

    return { stockByMaterialName: finalStockMap, inventoryRows: rows };
  }, [materials, transactions, scrapItems, activeMaterials, missingInventoryMaterials]);

  const createTransaction = async (input: CreateTxInput): Promise<TransactionWithItems> => {
    if (!uid) throw new Error('User belum login');
    if (input.items.length === 0) throw new Error('Keranjang barang tidak boleh kosong');

    // Validasi ketat stok pada SALE (tidak boleh minus)
    if (input.type === 'SALE') {
      const grouped = new Map<string, { name: string; totalWeight: number }>();
      for (const item of input.items) {
        if (item.isCustom) continue;
        const key = item.material.name.trim().toLowerCase();
        const prev = grouped.get(key);
        grouped.set(key, {
          name: item.material.name.trim(),
          totalWeight: (prev?.totalWeight ?? 0) + item.weight,
        });
      }
      for (const [key, entry] of grouped.entries()) {
        const available = stockByMaterialName.get(key) ?? 0;
        if (entry.totalWeight > available + 1e-9) {
          throw new Error(
            `Stok ${entry.name} tidak mencukupi! Tersedia: ${available.toFixed(2).replace(/\.?0+$/, '')} kg, dibutuhkan: ${entry.totalWeight.toFixed(2).replace(/\.?0+$/, '')} kg.`
          );
        }
      }
    }

    const now = Date.now();
    const userRef = doc(db, 'users', uid);

    // 1. Simpan material custom (isActive = false) agar kompatibel dengan Android
    for (const cart of input.items) {
      if (cart.isCustom) {
        await setDoc(doc(userRef, 'material_prices', cart.material.id), {
          id: cart.material.id,
          name: cart.material.name.trim(),
          unit: 'kg',
          currentPrice: Math.round(cart.pricePerKg),
          updatedAt: now,
          isActive: false,
        });
      }
    }

    // 2. Tangani pemasok / pembeli
    let finalSupplierId = input.supplierId.trim();
    const trimmedSupplierName = input.supplierName.trim();
    let existingSupplier = suppliers.find((s) => s.id === finalSupplierId);

    if (!existingSupplier && trimmedSupplierName) {
      existingSupplier = suppliers.find(
        (s) => s.name.trim().toLowerCase() === trimmedSupplierName.toLowerCase()
      );
      if (existingSupplier) finalSupplierId = existingSupplier.id;
    }

    const totalWeight = input.items.reduce((acc, i) => acc + i.weight, 0);
    const totalPrice = input.items.reduce((acc, i) => acc + i.subtotal, 0);

    if (!existingSupplier && trimmedSupplierName) {
      const newSupplierId = generateId();
      finalSupplierId = newSupplierId;
      await setDoc(doc(userRef, 'suppliers', newSupplierId), {
        id: newSupplierId,
        name: trimmedSupplierName,
        phone: '',
        address: '',
        totalTransactions: 1,
        totalValue: Math.round(totalPrice),
        createdAt: now,
      });
    } else if (existingSupplier) {
      await setDoc(doc(userRef, 'suppliers', existingSupplier.id), {
        id: existingSupplier.id,
        name: existingSupplier.name,
        phone: existingSupplier.phone,
        address: existingSupplier.address,
        totalTransactions: existingSupplier.totalTransactions + 1,
        totalValue: Math.round(existingSupplier.totalValue + totalPrice),
        createdAt: existingSupplier.createdAt,
      });
    }

    if (!finalSupplierId) {
      throw new Error('Nama pemasok / pabrik tidak boleh kosong');
    }

    // 3. Simpan transaksi ke users/{uid}/transactions/{txId}
    const txId = generateId();
    const txRecord: TransactionRecord = {
      id: txId,
      supplierId: finalSupplierId,
      type: input.type,
      receiptNumber: generateReceiptNumber(now),
      date: now,
      totalWeight,
      totalPrice: Math.round(totalPrice),
      notes: input.notes.trim(),
      paymentMethod: input.paymentMethod,
      createdAt: now,
      photoPath: '',
    };

    const txItems: TransactionItem[] = input.items.map((cart) => ({
      id: generateId(),
      transactionId: txId,
      materialId: cart.material.id,
      weight: cart.weight,
      pricePerKg: Math.round(cart.pricePerKg),
      subtotal: Math.round(cart.subtotal),
    }));

    await setDoc(doc(userRef, 'transactions', txId), {
      transaction: txRecord,
      items: txItems,
    });

    // 4. Update scrap_items di Firestore agar Android langsung sinkron
    for (const item of input.items) {
      if (item.isCustom) continue;
      const matName = item.material.name.trim();
      const key = matName.toLowerCase();
      const existingScrap = scrapItems.find(
        (s) => s.name.trim().toLowerCase() === key
      );
      const currentStock = stockByMaterialName.get(key) ?? 0;
      const newStock =
        input.type === 'SALE'
          ? Math.max(0, currentStock - item.weight)
          : currentStock + item.weight;

      if (existingScrap) {
        await setDoc(doc(userRef, 'scrap_items', existingScrap.id), {
          id: existingScrap.id,
          name: existingScrap.name,
          category: existingScrap.category,
          weightKg: existingScrap.weightKg,
          pricePerKg: existingScrap.pricePerKg,
          stockKg: newStock,
          imageUrl: existingScrap.imageUrl || '',
          description: existingScrap.description || 'Material standar',
          warehouseId: existingScrap.warehouseId || 'warehouse_main_01',
          createdAt: existingScrap.createdAt,
          updatedAt: now,
        });
      } else {
        const newScrapId = `item_${now}_${Math.floor(Math.random() * 9999)}`;
        await setDoc(doc(userRef, 'scrap_items', newScrapId), {
          id: newScrapId,
          name: matName,
          category: mapMaterialToCategory(matName),
          weightKg: 0,
          pricePerKg: item.pricePerKg,
          stockKg: input.type === 'SALE' ? 0 : item.weight,
          imageUrl: '',
          description: 'Material standar',
          warehouseId: 'warehouse_main_01',
          createdAt: now,
          updatedAt: now,
        });
      }
    }

    return { transaction: txRecord, items: txItems };
  };

  const deleteTransaction = async (txWithItems: TransactionWithItems) => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    const { transaction, items } = txWithItems;

    await deleteDoc(doc(userRef, 'transactions', transaction.id));

    const supplier = suppliers.find((s) => s.id === transaction.supplierId);
    if (supplier) {
      await setDoc(doc(userRef, 'suppliers', supplier.id), {
        id: supplier.id,
        name: supplier.name,
        phone: supplier.phone,
        address: supplier.address,
        totalTransactions: Math.max(0, supplier.totalTransactions - 1),
        totalValue: Math.max(0, supplier.totalValue - transaction.totalPrice),
        createdAt: supplier.createdAt,
      });
    }

    const materialMap = new Map(materials.map((m) => [m.id, m]));
    const now = Date.now();
    for (const item of items) {
      const mat = materialMap.get(item.materialId);
      if (!mat || !mat.isActive) continue;
      const key = mat.name.trim().toLowerCase();
      const existingScrap = scrapItems.find(
        (s) => s.name.trim().toLowerCase() === key
      );
      if (existingScrap) {
        const currentStock = stockByMaterialName.get(key) ?? existingScrap.stockKg;
        const newStock =
          transaction.type === 'SALE'
            ? currentStock + item.weight
            : Math.max(0, currentStock - item.weight);
        await setDoc(doc(userRef, 'scrap_items', existingScrap.id), {
          ...existingScrap,
          imageUrl: existingScrap.imageUrl || '',
          description: existingScrap.description || 'Material standar',
          stockKg: newStock,
          updatedAt: now,
        });
      }
    }
  };

  const saveMaterial = async (data: {
    id?: string;
    name: string;
    unit: string;
    currentPrice: number;
    isActive?: boolean;
  }) => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    const now = Date.now();
    const std = resolveStandardMaterial(data.name);
    const existingMat = materials.find(
      (m) => m.id === data.id || m.name.trim().toLowerCase() === data.name.trim().toLowerCase()
    );
    const id = existingMat?.id || data.id || std?.id || generateId();
    const payload: MaterialPrice = {
      id,
      name: data.name.trim(),
      unit: (data.unit || 'KG').trim().toUpperCase(),
      currentPrice: Math.round(data.currentPrice),
      updatedAt: now,
      isActive: data.isActive !== false,
    };
    await setDoc(doc(userRef, 'material_prices', id), payload);

    // Sinkronkan juga ke scrap_items jika material baru & aktif
    if (payload.isActive && payload.name.toLowerCase() !== 'lainnya') {
      const existingScrap = scrapItems.find(
        (s) => s.name.trim().toLowerCase() === payload.name.toLowerCase()
      );
      if (existingScrap) {
        await setDoc(doc(userRef, 'scrap_items', existingScrap.id), {
          ...existingScrap,
          name: payload.name,
          pricePerKg: payload.currentPrice,
          imageUrl: existingScrap.imageUrl || '',
          description: existingScrap.description || 'Material standar',
          updatedAt: now,
        });
      } else {
        const scrapId = `item_${now}_${Math.floor(Math.random() * 9999)}`;
        await setDoc(doc(userRef, 'scrap_items', scrapId), {
          id: scrapId,
          name: payload.name,
          category: mapMaterialToCategory(payload.name),
          weightKg: 0,
          pricePerKg: payload.currentPrice,
          stockKg: 0,
          imageUrl: '',
          description: 'Material standar',
          warehouseId: 'warehouse_main_01',
          createdAt: now,
          updatedAt: now,
        });
      }
    }
  };

  const deleteMaterial = async (material: MaterialPrice): Promise<'soft' | 'hard'> => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    const isUsed = transactions.some((t) =>
      t.items.some((i) => i.materialId === material.id)
    );
    if (isUsed) {
      await setDoc(doc(userRef, 'material_prices', material.id), {
        ...material,
        isActive: false,
        updatedAt: Date.now(),
      });
      return 'soft';
    } else {
      await deleteDoc(doc(userRef, 'material_prices', material.id));
      const matchingScrap = scrapItems.find(
        (s) => s.name.trim().toLowerCase() === material.name.trim().toLowerCase()
      );
      if (matchingScrap) {
        await deleteDoc(doc(userRef, 'scrap_items', matchingScrap.id));
      }
      return 'hard';
    }
  };

  const seedDefaultMaterials = async (): Promise<number> => {
    if (!uid) throw new Error('User belum login');
    const existingNames = new Set(materials.map((m) => m.name.trim().toLowerCase()));
    let added = 0;
    for (const def of STANDARD_MATERIALS) {
      if (!existingNames.has(def.name.toLowerCase())) {
        const scrapMatch = scrapItems.find(
          (s) => s.name.trim().toLowerCase() === def.name.toLowerCase()
        );
        await saveMaterial({
          id: def.id,
          name: def.name,
          unit: def.unit,
          currentPrice: Math.round(scrapMatch?.pricePerKg || def.currentPrice),
          isActive: true,
        });
        added++;
      }
    }
    return added;
  };

  const importMaterialsFromInventory = async (): Promise<number> => {
    if (!uid) throw new Error('User belum login');
    let added = 0;
    for (const item of missingInventoryMaterials) {
      const std = resolveStandardMaterial(item.name);
      await saveMaterial({
        id: std?.id,
        name: item.name.trim(),
        unit: 'kg',
        currentPrice: Math.max(0, Math.round(item.pricePerKg || std?.currentPrice || 0)),
        isActive: true,
      });
      added++;
    }
    return added;
  };

  const saveSupplier = async (data: {
    id?: string;
    name: string;
    phone: string;
    address: string;
  }): Promise<Supplier> => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    const existing = data.id ? suppliers.find((s) => s.id === data.id) : undefined;
    const supplier: Supplier = {
      id: existing?.id || generateId(),
      name: data.name.trim(),
      phone: data.phone.trim(),
      address: data.address.trim(),
      totalTransactions: existing?.totalTransactions ?? 0,
      totalValue: existing?.totalValue ?? 0,
      createdAt: existing?.createdAt ?? Date.now(),
    };
    await setDoc(doc(userRef, 'suppliers', supplier.id), supplier);
    return supplier;
  };

  const deleteSupplier = async (supplierId: string) => {
    if (!uid) throw new Error('User belum login');
    await deleteDoc(doc(db, 'users', uid, 'suppliers', supplierId));
  };

  const addExpense = async (data: {
    category: string;
    amount: number;
    description: string;
    date: number;
  }) => {
    if (!uid) throw new Error('User belum login');
    const id = generateId();
    const expense: Expense = {
      id,
      category: data.category,
      amount: Math.round(data.amount),
      description: data.description.trim(),
      date: data.date,
      createdAt: Date.now(),
    };
    await setDoc(doc(db, 'users', uid, 'expenses', id), expense);
  };

  const deleteExpense = async (expenseId: string) => {
    if (!uid) throw new Error('User belum login');
    await deleteDoc(doc(db, 'users', uid, 'expenses', expenseId));
  };

  const recalculateAndSyncStock = async () => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    const now = Date.now();
    for (const row of inventoryRows) {
      const existing = scrapItems.find(
        (s) => s.name.trim().toLowerCase() === row.name.trim().toLowerCase()
      );
      const targetId = existing?.id || row.id;
      await setDoc(doc(userRef, 'scrap_items', targetId), {
        id: targetId,
        name: row.name,
        category: row.category,
        weightKg: row.weightKg,
        pricePerKg: row.pricePerKg,
        stockKg: row.stockKg,
        imageUrl: row.imageUrl || '',
        description: row.description || 'Material standar',
        warehouseId: row.warehouseId || 'warehouse_main_01',
        createdAt: row.createdAt,
        updatedAt: now,
      });
    }
  };

  const saveInventoryItem = async (data: {
    id?: string;
    name: string;
    category: string;
    stockKg: number;
    pricePerKg: number;
    description: string;
  }) => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    const now = Date.now();
    const existing = data.id ? scrapItems.find((s) => s.id === data.id) : undefined;
    const itemId = existing?.id || `item_${now}_${Math.floor(Math.random() * 9999)}`;
    await setDoc(doc(userRef, 'scrap_items', itemId), {
      id: itemId,
      name: data.name.trim(),
      category: data.category || mapMaterialToCategory(data.name),
      weightKg: existing?.weightKg ?? 0,
      pricePerKg: Math.max(0, data.pricePerKg),
      stockKg: Math.max(0, data.stockKg),
      imageUrl: existing?.imageUrl || '',
      description: data.description.trim() || 'Material standar',
      warehouseId: existing?.warehouseId || 'warehouse_main_01',
      createdAt: existing?.createdAt ?? now,
      updatedAt: now,
    });
  };

  const deleteInventoryItem = async (itemId: string) => {
    if (!uid) throw new Error('User belum login');
    await deleteDoc(doc(db, 'users', uid, 'scrap_items', itemId));
  };

  const testFirestoreConnection = async (): Promise<string> => {
    if (!uid) return 'ERROR: User belum login!';
    try {
      const testRef = doc(db, 'users', uid, '_debug', 'web_connection');
      const ts = Date.now();
      await setDoc(testRef, {
        timestamp: ts,
        device: 'Web Browser',
        message: `test dari ${uid.slice(0, 8)}...`,
      });
      return `SUKSES! Koneksi Firestore baca/tulis aktif untuk UID ${uid.slice(0, 8)}...`;
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      return `GAGAL: ${msg}`;
    }
  };

  const refreshFromServer = async () => {
    if (!uid) throw new Error('User belum login');
    setSyncLoading(true);
    setSyncError(null);
    try {
      const userRef = doc(db, 'users', uid);
      const [txS, supS, matS, expS, scrS] = await Promise.all([
        getDocsFromServer(collection(userRef, 'transactions')),
        getDocsFromServer(collection(userRef, 'suppliers')),
        getDocsFromServer(collection(userRef, 'material_prices')),
        getDocsFromServer(collection(userRef, 'expenses')),
        getDocsFromServer(collection(userRef, 'scrap_items')),
      ]);

      const toList = <T,>(
        snap: import('firebase/firestore').QuerySnapshot,
        mapper: (id: string, d: Record<string, unknown>) => T
      ) => snap.docs.map((d) => mapper(d.id, d.data()));

      const txList = toList(txS, (docId, data) => {
        const txMap = ((data.transaction as Record<string, unknown>) || data) as Record<string, unknown>;
        const txId = String(txMap.id ?? docId);
        const tx: TransactionRecord = {
          id: txId,
          supplierId: String(txMap.supplierId ?? ''),
          type: txMap.type === 'SALE' ? 'SALE' : 'PURCHASE',
          receiptNumber: String(txMap.receiptNumber ?? ''),
          date: toEpochMillis(txMap.date, 0),
          totalWeight: Number(txMap.totalWeight ?? 0),
          totalPrice: Number(txMap.totalPrice ?? 0),
          notes: txMap.notes ? String(txMap.notes) : '',
          paymentMethod: String(txMap.paymentMethod ?? 'TUNAI'),
          createdAt: toEpochMillis(txMap.createdAt, Date.now()),
          photoPath: txMap.photoPath ? String(txMap.photoPath) : '',
        };
        const rawItems = Array.isArray(data.items) ? data.items : [];
        const items: TransactionItem[] = rawItems.map((m: Record<string, unknown>) => ({
          id: String(m.id ?? generateId()),
          transactionId: String(m.transactionId ?? txId),
          materialId: String(m.materialId ?? ''),
          weight: Number(m.weight ?? 0),
          pricePerKg: Number(m.pricePerKg ?? 0),
          subtotal: Number(m.subtotal ?? 0),
        }));
        return { transaction: tx, items };
      }).sort((a, b) => b.transaction.date - a.transaction.date);

      const supList = toList(supS, (docId, d) => ({
        id: String(d.id ?? docId),
        name: String(d.name ?? ''),
        phone: String(d.phone ?? ''),
        address: String(d.address ?? ''),
        totalTransactions: Number(d.totalTransactions ?? 0),
        totalValue: Number(d.totalValue ?? 0),
        createdAt: toEpochMillis(d.createdAt, Date.now()),
      })).sort((a, b) => a.name.localeCompare(b.name, 'id'));

      const matList = toList(matS, (docId, d) => {
        const rawActive = d.isActive !== undefined ? d.isActive : d.active;
        const isActive =
          rawActive !== false &&
          rawActive !== 0 &&
          String(rawActive).toLowerCase() !== 'false';
        return {
          id: String(d.id ?? docId),
          name: String(d.name ?? ''),
          unit: String(d.unit ?? 'KG'),
          currentPrice: Number(d.currentPrice ?? 0),
          updatedAt: toEpochMillis(d.updatedAt, Date.now()),
          isActive,
        };
      }).sort((a, b) => a.name.localeCompare(b.name, 'id'));

      const expList = toList(expS, (docId, d) => ({
        id: String(d.id ?? docId),
        category: String(d.category ?? 'Lainnya'),
        amount: Number(d.amount ?? 0),
        description: d.description ? String(d.description) : '',
        date: toEpochMillis(d.date, Date.now()),
        createdAt: toEpochMillis(d.createdAt, Date.now()),
      })).sort((a, b) => b.date - a.date);

      const scrList = toList(scrS, (docId, d) => ({
        id: String(d.id ?? docId),
        name: String(d.name ?? ''),
        category: String(d.category ?? 'LAINNYA'),
        weightKg: Number(d.weightKg ?? 0),
        pricePerKg: Number(d.pricePerKg ?? 0),
        stockKg: Number(d.stockKg ?? 0),
        imageUrl: d.imageUrl ? String(d.imageUrl) : '',
        description: d.description ? String(d.description) : '',
        warehouseId: String(d.warehouseId ?? 'warehouse_main_01'),
        createdAt: toEpochMillis(d.createdAt, Date.now()),
        updatedAt: toEpochMillis(d.updatedAt, Date.now()),
      })).sort((a, b) => a.name.localeCompare(b.name, 'id'));

      setTransactions(txList);
      setRawSuppliers(supList);
      setMaterials(matList);
      setExpenses(expList);
      setScrapItems(scrList);
      setLastSyncedAt(Date.now());
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      setSyncError(msg);
      throw err;
    } finally {
      setSyncLoading(false);
    }
  };

  const importLegacyRootData = async (): Promise<number> => {
    if (!uid) throw new Error('User belum login');
    const userRef = doc(db, 'users', uid);
    let imported = 0;
    const cols = ['material_prices', 'suppliers', 'transactions', 'expenses', 'scrap_items'] as const;
    for (const colName of cols) {
      const snap = await getDocs(collection(db, colName));
      for (const d of snap.docs) {
        const data = d.data();
        if (colName === 'material_prices') {
          const rawActive = data.isActive !== undefined ? data.isActive : data.active;
          const isActive = rawActive !== false && rawActive !== 0 && String(rawActive).toLowerCase() !== 'false';
          await setDoc(doc(userRef, colName, d.id), {
            id: String(data.id ?? d.id),
            name: String(data.name ?? ''),
            unit: String(data.unit ?? 'KG'),
            currentPrice: Number(data.currentPrice ?? 0),
            updatedAt: toEpochMillis(data.updatedAt, Date.now()),
            isActive,
          });
        } else {
          await setDoc(doc(userRef, colName, d.id), data);
        }
        imported++;
      }
    }
    return imported;
  };

  return (
    <DataContext.Provider
      value={{
        transactions,
        suppliers,
        materials,
        activeMaterials,
        inactiveMaterials,
        scrapItems,
        inventoryRows,
        missingInventoryMaterials,
        stockByMaterialName,
        expenses,
        syncLoading,
        syncError,
        lastSyncedAt,
        createTransaction,
        deleteTransaction,
        saveMaterial,
        deleteMaterial,
        seedDefaultMaterials,
        importMaterialsFromInventory,
        saveSupplier,
        deleteSupplier,
        addExpense,
        deleteExpense,
        recalculateAndSyncStock,
        saveInventoryItem,
        deleteInventoryItem,
        testFirestoreConnection,
        refreshFromServer,
        legacyRootCount,
        importLegacyRootData,
      }}
    >
      {children}
    </DataContext.Provider>
  );
};

export function useScrapData(): DataContextValue {
  const ctx = useContext(DataContext);
  if (!ctx) throw new Error('useScrapData must be used inside DataProvider');
  return ctx;
}
