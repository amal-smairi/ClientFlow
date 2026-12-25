import { lazy, Suspense, useEffect } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate, useLocation } from 'react-router-dom';
import ScrollToAnchor from './components/ScrollToAnchor';
import { refreshUserProfile, getToken } from './services/api';
const LandingPage = lazy(() => import('./pages/LandingPage'));
const LoginPage = lazy(() => import('./pages/LoginPage'));
const SignupPage = lazy(() => import('./pages/SignupPage'));
const Dashboard = lazy(() => import('./pages/Dashboard'));
const Integrations = lazy(() => import('./pages/Integrations'));
const Changelog = lazy(() => import('./pages/Changelog'));
const Documentation = lazy(() => import('./pages/Documentation'));
const Careers = lazy(() => import('./pages/Careers'));
const Blog = lazy(() => import('./pages/Blog'));
const Contact = lazy(() => import('./pages/Contact'));
const Partners = lazy(() => import('./pages/Partners'));
const PrivacyPolicy = lazy(() => import('./pages/PrivacyPolicy'));
const TermsOfService = lazy(() => import('./pages/TermsOfService'));
const CookiePolicy = lazy(() => import('./pages/CookiePolicy'));
const Security = lazy(() => import('./pages/Security'));
const DemoPage = lazy(() => import('./pages/DemoPage'));
const UnsubscribePage = lazy(() => import('./pages/UnsubscribePage'));
const PublicFormPage = lazy(() => import('./pages/PublicFormPage'));

const ForgotPassword = lazy(() => import('./pages/ForgotPassword'));
const ResetPassword = lazy(() => import('./pages/ResetPassword'));

function AppContent() {
  const location = useLocation();

  useEffect(() => {
    const token = getToken();
    if (token) {
      refreshUserProfile();
    }
  }, [location.pathname]);

  return (
    <div className="min-h-screen transition-colors duration-300">
      <Suspense
        fallback={
          <div className="min-h-[60vh] flex items-center justify-center crm-muted" role="status">
            Opening CRM…
          </div>
        }
      >
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/signup" element={<SignupPage />} />
          <Route path="/forgot-password" element={<ForgotPassword />} />
          <Route path="/reset-password" element={<ResetPassword />} />
          <Route path="/accept-invitation" element={<ResetPassword invitation />} />
          <Route path="/demo/*" element={<DemoPage />} />
          <Route path="/unsubscribe" element={<UnsubscribePage />} />
          <Route path="/forms/:token" element={<PublicFormPage />} />
          <Route path="/dashboard/*" element={<Dashboard />} />

          {/* Footer Pages */}
          <Route path="/integrations" element={<Integrations />} />
          <Route path="/changelog" element={<Changelog />} />
          <Route path="/docs" element={<Documentation />} />
          <Route path="/careers" element={<Careers />} />
          <Route path="/blog" element={<Blog />} />
          <Route path="/contact" element={<Contact />} />
          <Route path="/partners" element={<Partners />} />
          <Route path="/privacy" element={<PrivacyPolicy />} />
          <Route path="/terms" element={<TermsOfService />} />
          <Route path="/cookies" element={<CookiePolicy />} />
          <Route path="/security" element={<Security />} />

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Suspense>
    </div>
  );
}

import { ThemeProvider } from './context/ThemeContext';

function App() {
  return (
    <ThemeProvider>
      <Router>
        <ScrollToAnchor />
        <AppContent />
      </Router>
    </ThemeProvider>
  );
}

export default App;
