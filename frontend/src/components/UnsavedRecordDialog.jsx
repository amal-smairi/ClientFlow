import { Button, Modal } from './ui/Primitives';

export default function UnsavedRecordDialog({ guard, saving }) {
  return (
    <Modal
      open={Boolean(guard.pending)}
      title="Discard unsaved changes?"
      onClose={guard.keepEditing}
      footer={
        <>
          <Button onClick={guard.keepEditing}>Keep editing</Button>
          <Button variant="danger" disabled={saving} onClick={guard.discardChanges}>
            Discard changes
          </Button>
        </>
      }
    >
      <p>You have unsaved changes. Leaving this page will discard them.</p>
      {saving && <p className="crm-muted text-sm">Wait for the current save to finish.</p>}
    </Modal>
  );
}
