#!/usr/bin/env bash
# Sube el proyecto a GitHub. Se puede repetir sin miedo: si ya está subido, no rompe nada.
set -euo pipefail
cd "$(dirname "$0")"

REPO="ebanoajedrez/ebano-training"

git branch -M main

printf 'Comprobando si existe https://github.com/%s … ' "$REPO"
codigo=$(curl -s -o /dev/null -w "%{http_code}" "https://github.com/$REPO" || echo 000)
echo "$codigo"

if [ "$codigo" != "200" ]; then
  cat <<MENSAJE

El repositorio todavía NO existe en GitHub (respuesta $codigo).
Hay que crearlo primero, vacío, desde el navegador:

  1. Abre  https://github.com/new
  2. Repository name:  ebano-training
  3. Public
  4. NO marques "Add a README file", ni .gitignore, ni licencia
  5. Create repository

Después vuelve a ejecutar este script.

MENSAJE
  exit 1
fi

if ! git remote get-url origin >/dev/null 2>&1; then
  git remote add origin "https://github.com/$REPO.git"
fi

git push -u origin main

echo
echo "Publicado en https://github.com/$REPO"
echo "Falta la release: Releases → Draft a new release → tag v0.26.1 → adjuntar"
echo "  apk/EbanoTraining-0.26.1-arm64.apk  y  apk/EbanoTraining-0.26.1-x86_64.apk"
