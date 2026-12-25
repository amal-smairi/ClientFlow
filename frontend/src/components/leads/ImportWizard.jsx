import { useWorkspace } from '../../context/WorkspaceContext';
import { ErrorMessage } from '../ui/Primitives';
import { CsvImportDialog } from '../../pages/dashboard/ModuleWorkspace';
export default function ImportWizard({ onClose, onComplete }) {
  const { modules } = useWorkspace();
  const module = modules.find((item) => item.key === 'leads');
  if (!module)
    return (
      <ErrorMessage>
        Lead import is unavailable until the workspace metadata is loaded.
      </ErrorMessage>
    );
  return (
    <CsvImportDialog
      open
      onClose={onClose}
      onComplete={onComplete}
      module={module}
      fields={module.fields}
    />
  );
}
