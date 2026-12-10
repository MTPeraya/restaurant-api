import { useState } from "react";
import api from "../api/axios";
import { useNavigate } from "react-router-dom";
import GoogleLoginButton from "../components/GoogleLoginButton";

export default function Login() {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const navigate = useNavigate();

  async function handleLogin(e) {
    e.preventDefault();
    try {
      const res = await api.post("/api/auth/login", {
        username,
        password,
      });
      console.log("Login OK", res.data);
      navigate("/restaurant");
    } catch (err) {
      console.error("Login error:", err);
      alert("Invalid login");
    }
  }

  return (
    <div style={{ padding: "2rem", maxWidth: 400, margin: "0 auto" }}>
      <h1>Login</h1>
      <form
        onSubmit={handleLogin}
        style={{ display: "flex", flexDirection: "column", gap: "0.75rem" }}
      >
        <input
          type="text"
          placeholder="Username"
          value={username}
          onChange={(e) => setUsername(e.target.value)}
          required
        />
        <input
          type="password"
          placeholder="Password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button type="submit">Login</button>
      </form>
      <p style={{ marginTop: "1rem" }}>
        Don&apos;t have an account?{" "}
        <a href="/register" style={{ textDecoration: "underline" }}>
          Register here
        </a>
      </p>
      <h2 style={{ marginTop: "1.5rem", fontSize: "1.1rem" }}>Google Login</h2>
      <GoogleLoginButton />
    </div>
  );
}
