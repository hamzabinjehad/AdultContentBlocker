import type { PropsWithChildren } from "react";
import "./theme.css";

/** No close button, as in the native design A: "Continue with Free" and system back close it. */
export default function Layout({ children }: PropsWithChildren) {
  return <div className="shell">{children}</div>;
}
