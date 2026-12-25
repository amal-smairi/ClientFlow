import { Navigate, useSearchParams } from 'react-router-dom';
export default function CustomersPage() {
  const [params] = useSearchParams();
  const id = params.get('viewId');
  return <Navigate to={'/dashboard/contacts' + (id ? '/' + encodeURIComponent(id) : '')} replace />;
}
