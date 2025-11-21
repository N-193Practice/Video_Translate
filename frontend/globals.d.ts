// CSS modules
declare module "*.module.css" {
  const classes: { readonly [key: string]: string };
  export default classes;
}

// Global CSS files (side-effect imports)
// These are imported for their side effects only
declare module "*.css";
declare module "@/styles/globals.css";

