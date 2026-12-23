import { Suspense, lazy } from 'react';
import { Box, CircularProgress, Stack, Typography } from '@mui/material';
import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ROLES } from '../constants';
import ProtectedRoute from './ProtectedRoute';
import DashboardLayout from '../layouts/DashboardLayout';

import AuthPage from '../pages/auth/AuthPage';

const StudentDashboardPage = lazy(() => import('../pages/student/StudentDashboardPage'));
const SubmitRequestPage = lazy(() => import('../pages/student/SubmitRequestPage'));
const MyRequestsPage = lazy(() => import('../pages/student/MyRequestsPage'));
const StudentProfilePage = lazy(() => import('../pages/student/StudentProfilePage'));
const StaffDashboardPage = lazy(() => import('../pages/staff/StaffDashboardPage'));
const RequestsQueuePage = lazy(() => import('../pages/staff/RequestsQueuePage'));
const TasksWorkflowPage = lazy(() => import('../pages/staff/TasksWorkflowPage'));
const AdminDashboardPage = lazy(() => import('../pages/admin/AdminDashboardPage'));
const AdminAnalyticsPage = lazy(() => import('../pages/admin/AdminAnalyticsPage'));
const UsersPage = lazy(() => import('../pages/admin/UsersPage'));
const DepartmentsPage = lazy(() => import('../pages/admin/DepartmentsPage'));
const StaffDirectoryPage = lazy(() => import('../pages/admin/StaffDirectoryPage'));
const RequestDetailsPage = lazy(() => import('../pages/shared/RequestDetailsPage'));
const NotificationsPage = lazy(() => import('../pages/shared/NotificationsPage'));

function RouteLoader() {
  return (
    <Box
      sx={{
        display: 'flex',
        justifyContent: 'center',
        alignItems: 'center',
        minHeight: '50vh',
      }}
    >
      <Stack spacing={1.5} sx={{ alignItems: 'center' }}>
        <CircularProgress size={28} />
        <Typography variant="body2" color="text.secondary">
          Loading view...
        </Typography>
      </Stack>
    </Box>
  );
}

function RootRedirect() {
  const { isAuthenticated, role, loading, getDashboardPathForRole } = useAuth();
  if (loading) {
    return (
      <Box
        sx={{
          display: 'flex',
          justifyContent: 'center',
          alignItems: 'center',
          minHeight: '100vh',
        }}
      >
        <Stack spacing={2} sx={{ alignItems: 'center' }}>
          <CircularProgress />
          <Typography variant="body2" color="text.secondary">
            Loading Resolve360...
          </Typography>
        </Stack>
      </Box>
    );
  }
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={getDashboardPathForRole(role)} replace />;
}

export default function AppRoutes() {
  const { isAuthenticated, role, getDashboardPathForRole } = useAuth();

  return (
    <Suspense fallback={<RouteLoader />}>
      <Routes>
      <Route path="/" element={<RootRedirect />} />

      <Route
        path="/login"
        element={
          isAuthenticated ? (
            <Navigate to={getDashboardPathForRole(role)} replace />
          ) : (
            <AuthPage initialMode="login" />
          )
        }
      />
      <Route
        path="/register"
        element={
          isAuthenticated ? (
            <Navigate to={getDashboardPathForRole(role)} replace />
          ) : (
            <AuthPage initialMode="register" />
          )
        }
      />

      <Route element={<ProtectedRoute allowedRoles={[ROLES.STUDENT]} />}>
        <Route element={<DashboardLayout />}>
          <Route path="/student/dashboard" element={<StudentDashboardPage />} />
          <Route path="/student/submit-request" element={<SubmitRequestPage />} />
          <Route path="/student/requests" element={<MyRequestsPage />} />
          <Route path="/student/requests/:id" element={<RequestDetailsPage />} />
          <Route path="/student/notifications" element={<NotificationsPage />} />
          <Route path="/student/profile" element={<StudentProfilePage />} />
        </Route>
      </Route>

      <Route element={<ProtectedRoute allowedRoles={[ROLES.STAFF]} />}>
        <Route element={<DashboardLayout />}>
          <Route path="/staff/dashboard" element={<StaffDashboardPage />} />
          <Route path="/staff/requests" element={<RequestsQueuePage />} />
          <Route path="/staff/requests/:id" element={<RequestDetailsPage />} />
          <Route path="/staff/tasks" element={<TasksWorkflowPage />} />
          <Route path="/staff/notifications" element={<NotificationsPage />} />
        </Route>
      </Route>

      <Route element={<ProtectedRoute allowedRoles={[ROLES.ADMIN]} />}>
        <Route element={<DashboardLayout />}>
          <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
          <Route path="/admin/analytics" element={<AdminAnalyticsPage />} />
          <Route path="/admin/requests" element={<RequestsQueuePage />} />
          <Route path="/admin/requests/:id" element={<RequestDetailsPage />} />
          <Route path="/admin/tasks" element={<TasksWorkflowPage />} />
          <Route path="/admin/users" element={<UsersPage />} />
          <Route path="/admin/departments" element={<DepartmentsPage />} />
          <Route path="/admin/staff" element={<StaffDirectoryPage />} />
          <Route path="/admin/notifications" element={<NotificationsPage />} />
        </Route>
      </Route>

      <Route path="*" element={<RootRedirect />} />
      </Routes>
    </Suspense>
  );
}
