import React, { useEffect, useState } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import { DataProvider } from './context/DataContext';
import { AppPage } from './types/models';
import { AppShell } from './components/AppShell';
import { AuthPage } from './pages/AuthPage';
import { DashboardPage } from './pages/DashboardPage';
import { NewTransactionPage } from './pages/NewTransactionPage';
import { TransactionsPage } from './pages/TransactionsPage';
import { InventoryPage } from './pages/InventoryPage';
import { PricesPage } from './pages/PricesPage';
import { SuppliersPage } from './pages/SuppliersPage';
import { ExpensesPage } from './pages/ExpensesPage';
import { ReportsPage } from './pages/ReportsPage';
import { ProfilePage } from './pages/ProfilePage';
import { initSavedAppearance } from './utils/theme';

const MainApp: React.FC = () => {
  const { firebaseUser, loading } = useAuth();
  const [page, setPage] = useState<AppPage>('dashboard');

  useEffect(() => {
    initSavedAppearance();
  }, []);

  if (loading) {
    return (
      <div className="min-h-screen bg-surface-bg flex flex-col items-center justify-center gap-3">
        <img
          src={`${import.meta.env.BASE_URL}logo-resarean.png`}
          alt="Logo RESAREAN LOGAM"
          className="w-14 h-14 rounded-2xl object-cover shadow-md animate-pulse"
        />
        <p className="text-sm font-medium text-slate-600">Memuat RESAREAN LOGAM...</p>
      </div>
    );
  }

  if (!firebaseUser) {
    return <AuthPage />;
  }

  return (
    <DataProvider>
      <AppShell currentPage={page} onNavigate={setPage}>
        {page === 'dashboard' && <DashboardPage onNavigate={setPage} />}
        {page === 'new-transaction' && <NewTransactionPage />}
        {page === 'transactions' && <TransactionsPage />}
        {page === 'inventory' && <InventoryPage />}
        {page === 'prices' && <PricesPage />}
        {page === 'suppliers' && <SuppliersPage />}
        {page === 'expenses' && <ExpensesPage />}
        {page === 'reports' && <ReportsPage />}
        {page === 'profile' && <ProfilePage onNavigate={setPage} />}
      </AppShell>
    </DataProvider>
  );
};

export function App() {
  return (
    <AuthProvider>
      <MainApp />
    </AuthProvider>
  );
}

export default App;
