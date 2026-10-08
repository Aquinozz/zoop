/**
 * Reduz a foto para caber em `maxLado` pixels e a regrava em JPEG, já na orientação certa.
 * Deixa o envio leve, ocupa pouco espaço no banco e remove os metadados do arquivo (como a localização).
 * Se o navegador não conseguir processar a imagem, devolve o arquivo original.
 */
export async function reduzirImagem(file: File, maxLado = 1600, qualidade = 0.85): Promise<File> {
  try {
    const bitmap = await createImageBitmap(file, { imageOrientation: "from-image" });
    const escala = Math.min(1, maxLado / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.round(bitmap.width * escala);
    canvas.height = Math.round(bitmap.height * escala);
    const ctx = canvas.getContext("2d");
    if (!ctx) return file;
    // JPEG não tem transparência: PNG com fundo transparente fica sobre branco.
    ctx.fillStyle = "#fff";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/jpeg", qualidade));
    if (!blob) return file;
    return new File([blob], `${file.name.replace(/\.[^.]+$/, "")}.jpg`, { type: "image/jpeg" });
  } catch {
    return file;
  }
}
