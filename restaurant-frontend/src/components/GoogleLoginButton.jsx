import { useEffect, useRef } from "react";
import api from "../api/axios";
import { useNavigate } from "react-router-dom";

const GOOGLE_CLIENT_ID =
  import.meta.env.VITE_GOOGLE_CLIENT_ID ||
  "YOUR_GOOGLE_CLIENT_ID.apps.googleusercontent.com";

export default function GoogleLoginButton() {
  const buttonRef = useRef(null);
  const navigate = useNavigate();

  useEffect(() => {
    if (!window.google || !buttonRef.current) return;

    const handleCredentialResponse = async (response) => {
      try {
        const googleIdToken = response.credential;
        await api.post("/api/auth/google", {
          credential: googleIdToken,
        });
        navigate("/restaurant");
      } catch (err) {
        console.error("Google login failed", err);
      }
    };

    window.google.accounts.id.initialize({
      client_id: GOOGLE_CLIENT_ID,
      callback: handleCredentialResponse,
    });

    window.google.accounts.id.renderButton(buttonRef.current, {
      theme: "outline",
      size: "large",
      text: "continue_with",
      shape: "rectangular",
      width: 240,
    });
  }, [navigate]);

  return <div ref={buttonRef}></div>;
}
