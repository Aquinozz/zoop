import type { Metadata } from "next";
import "@fontsource-variable/plus-jakarta-sans";
import "./globals.css";
import "./experience.css";
import { AuthProvider } from "@/lib/auth";

const siteUrl = process.env.NEXT_PUBLIC_SITE_URL ?? "http://localhost:3000";

export const metadata: Metadata = {
  metadataBase: new URL(siteUrl),
  title: "Zoop — Conectando quem ama, com quem cuida",
  description:
    "Serviços e profissionais para cuidar do seu pet em um só lugar.",
  other: {
    "theme-color": "#002724",
  },
  openGraph: {
    title: "Zoop — Conectando quem ama, com quem cuida",
    description: "Serviços e profissionais para o seu pet.",
    type: "website",
    images: [{ url: "/og.jpg", width: 1200, height: 630, alt: "Zoop" }],
  },
  twitter: {
    card: "summary_large_image",
    title: "Zoop — Conectando quem ama, com quem cuida",
    description: "Serviços e profissionais para o seu pet.",
    images: ["/og.jpg"],
  },
  icons: {
    icon: [
      { url: "/favicon.ico", sizes: "any" },
      { url: "/icon.png", type: "image/png", sizes: "512x512" },
    ],
    shortcut: "/favicon.ico",
    apple: "/apple-icon.png",
  },
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="pt-BR">
      {/* Permite instalar o site como app no celular. Relativo: o metadata.manifest sairia com o metadataBase. */}
      <head><link rel="manifest" href="/manifest.webmanifest" /></head>
      <body className="antialiased">
        <AuthProvider>{children}</AuthProvider>
      </body>
    </html>
  );
}
