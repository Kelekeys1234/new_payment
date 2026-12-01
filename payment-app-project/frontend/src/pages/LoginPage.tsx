import { useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { authService } from "../services/authService";
import { getErrorMessage } from "../services/api";
import { useAuth } from "../context/AuthContext";

type Step = "identifier" | "password" | "activate";

interface RedirectState {
  from?: string;
  phoneNumber?: string;
  email?: string;
}

export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { login, activate } = useAuth();
  const redirectState = (location.state as RedirectState | null) ?? null;

  const [step, setStep] = useState<Step>("identifier");
  const [identifier, setIdentifier] = useState("");
  const [otp, setOtp] = useState("");
  const [password, setPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");

  const [notRegistered, setNotRegistered] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  function afterAuth(user: { admin: boolean }) {
    const destination = redirectState?.from ?? (user.admin ? "/payments" : "/my-payments");
    navigate(destination, { replace: true });
  }

  async function handlePhoneSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setNotRegistered(false);
    const trimmed = identifier.trim();
    if (!trimmed) {
      setError("Enter your email address or phone number.");
      return;
    }

    setSubmitting(true);
    try {
      const status = await authService.status(trimmed);
      if (!status.registered) {
        setNotRegistered(true);
        return;
      }
      if (!status.activated) {
        setOtp("");
        setStep("activate");
        const delivery = await authService.requestOtp(trimmed);
        setNotice(delivery.message);
      } else {
        setStep("password");
      }
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  }

  async function handlePasswordSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    if (!password) {
      setError("Enter your password.");
      return;
    }

    setSubmitting(true);
    try {
      const user = await login({ identifier: identifier.trim(), password });
      afterAuth(user);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleActivateSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    if (!otp.trim()) {
      setError("Enter the verification code we sent you.");
      return;
    }
    if (newPassword.length < 8) {
      setError("Password must be at least 8 characters.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    setSubmitting(true);
    try {
      const user = await activate({
        identifier: identifier.trim(),
        otp: otp.trim(),
        password: newPassword,
      });
      afterAuth(user);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleResendOtp() {
    setError(null);
    setNotice(null);
    setSubmitting(true);
    try {
      const delivery = await authService.requestOtp(identifier.trim());
      setOtp("");
      setNotice(delivery.message);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  }

  function backToPhoneStep() {
    setStep("identifier");
    setError(null);
    setNotRegistered(false);
    setPassword("");
    setNewPassword("");
    setConfirmPassword("");
    setOtp("");
  }

  return (
    <>
      <div className="page-header">
        <p className="page-eyebrow">Account</p>
        <h1 className="page-title">
          {step === "identifier" && "Sign in"}
          {step === "password" && "Enter your password"}
          {step === "activate" && (identifier.includes("@") ? "Verify your email" : "Verify your phone")}
        </h1>
        <p className="page-subtitle">
          {step === "identifier" && "Enter the email address or phone number you registered with."}
          {step === "password" && "Welcome back. Enter your password to continue."}
          {step === "activate" && "Enter the 6-digit verification code, then choose a password for your wallet account."}
        </p>
      </div>

      {step === "identifier" && (
        <form className="card" onSubmit={handlePhoneSubmit} noValidate>
          <div className="field">
            <label className="field-label" htmlFor="identifier">
              Email or phone number<span className="field-required">*</span>
            </label>
            <input
              id="identifier"
              className={"text-input" + (error ? " has-error" : "")}
              type="text"
              autoComplete="username"
              placeholder="name@example.com or +2348012345678"
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
              autoFocus
            />
            {error && <div className="field-error">{error}</div>}
          </div>

          {notRegistered && (
            <div className="user-status not-found" style={{ marginBottom: 20 }}>
              We couldn't find this email or phone number in our membership records.
              <button
                className="btn btn-secondary btn-small"
                type="button"
                style={{ marginLeft: "auto" }}
                onClick={() => navigate("/register", { state: { phoneNumber: identifier.trim().includes("@") ? "" : identifier.trim(), email: identifier.trim().includes("@") ? identifier.trim() : "" } })}
              >
              Join
              </button>
            </div>
          )}

          <button className="btn btn-primary" type="submit" disabled={submitting}>
            {submitting && <span className="spinner" />}
            {submitting ? "Checking..." : "Continue"}
          </button>
        </form>
      )}

      {step === "password" && (
        <form className="card" onSubmit={handlePasswordSubmit} noValidate>
          <div className="field">
            <label className="field-label" htmlFor="password">
              Password<span className="field-required">*</span>
            </label>
            <input
              id="password"
              className={"text-input" + (error ? " has-error" : "")}
              type="password"
              placeholder="Your password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoFocus
            />
            {error && <div className="field-error">{error}</div>}
          </div>

          <button className="btn btn-primary" type="submit" disabled={submitting}>
            {submitting && <span className="spinner" />}
            {submitting ? "Signing in..." : "Sign in"}
          </button>
          <button
            className="btn btn-secondary"
            type="button"
            style={{ width: "100%", marginTop: 10 }}
            onClick={backToPhoneStep}
          >
            Use a different number
          </button>
        </form>
      )}

      {step === "activate" && (
        <form className="card" onSubmit={handleActivateSubmit} noValidate>
          <div className="field">
            <label className="field-label" htmlFor="otp">
              {identifier.includes("@") ? "Email verification code" : "SMS verification code"}
              <span className="field-required">*</span>
            </label>
            <input id="otp" className={"text-input" + (error ? " has-error" : "")} type="text" inputMode="numeric" autoComplete="one-time-code" placeholder="6-digit code" value={otp} onChange={(e) => setOtp(e.target.value)} autoFocus />
          </div>
          <div className="field">
            <label className="field-label" htmlFor="newPassword">
              Choose a password<span className="field-required">*</span>
            </label>
            <input
              id="newPassword"
              className="text-input"
              type="password"
              placeholder="At least 8 characters"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
          </div>

          <div className="field">
            <label className="field-label" htmlFor="confirmPassword">
              Confirm password<span className="field-required">*</span>
            </label>
            <input
              id="confirmPassword"
              className={"text-input" + (error ? " has-error" : "")}
              type="password"
              placeholder="Re-enter password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
            />
          </div>

          {notice && <p className="page-subtitle" role="status">{notice}</p>}
          {error && <div className="field-error" style={{ marginBottom: 16 }}>{error}</div>}
          <button className="btn btn-secondary" type="button" style={{ width: "100%", marginBottom: 10 }} onClick={handleResendOtp} disabled={submitting}>
            {submitting ? "Sending code..." : "Resend verification code"}
          </button>
          <button className="btn btn-primary" type="submit" disabled={submitting}>
            {submitting && <span className="spinner" />}
            {submitting ? "Creating account..." : "Create password & continue"}
          </button>
        </form>
      )}
    </>
  );
}
