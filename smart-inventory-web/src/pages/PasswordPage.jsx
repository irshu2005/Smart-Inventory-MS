import { PageHeader } from "../ui";
import PasswordForm from "../PasswordForm";

export default function PasswordPage() {
  return (
    <div>
      <PageHeader kicker="Account" title="Change username / password" />
      <div className="panel" style={{ maxWidth: 560 }}>
        <PasswordForm />
      </div>
    </div>
  );
}
