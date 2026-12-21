import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "PING",
    short_name: "PING",
    description: "Your turn. One Ping.",
    start_url: "/",
    display: "standalone",
    background_color: "#0B0D11",
    theme_color: "#0B0D11",
    icons: [{ src: "/icon.svg", sizes: "any", type: "image/svg+xml", purpose: "any" }],
  };
}
