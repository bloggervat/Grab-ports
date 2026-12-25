const fs = require("node:fs/promises");
const path = require("node:path");
const sharp = require("sharp");

const source = path.resolve(
  __dirname,
  "../../android/app/src/main/res/drawable-nodpi/grab_logo.webp"
);
const output = path.resolve(__dirname, "../assets/grab.ico");
const sizes = [16, 24, 32, 48, 64, 128, 256];

async function main() {
  await fs.access(source);
  await fs.mkdir(path.dirname(output), { recursive: true });

  const images = [];
  for (const size of sizes) {
    const png = await sharp(source)
      .resize(size, size, {
        fit: "contain",
        background: { r: 0, g: 0, b: 0, alpha: 0 }
      })
      .png()
      .toBuffer();

    images.push({ size, png });
  }

  const header = Buffer.alloc(6);
  header.writeUInt16LE(0, 0);
  header.writeUInt16LE(1, 2);
  header.writeUInt16LE(images.length, 4);

  const directory = Buffer.alloc(16 * images.length);
  let imageOffset = header.length + directory.length;

  images.forEach(({ size, png }, index) => {
    const entryOffset = index * 16;
    directory.writeUInt8(size === 256 ? 0 : size, entryOffset);
    directory.writeUInt8(size === 256 ? 0 : size, entryOffset + 1);
    directory.writeUInt8(0, entryOffset + 2);
    directory.writeUInt8(0, entryOffset + 3);
    directory.writeUInt16LE(1, entryOffset + 4);
    directory.writeUInt16LE(32, entryOffset + 6);
    directory.writeUInt32LE(png.length, entryOffset + 8);
    directory.writeUInt32LE(imageOffset, entryOffset + 12);
    imageOffset += png.length;
  });

  await fs.writeFile(output, Buffer.concat([
    header,
    directory,
    ...images.map(({ png }) => png)
  ]));

  console.log(`Generated Windows icon: ${output}`);
}

main().catch((error) => {
  console.error("Could not generate Grab icon:", error);
  process.exitCode = 1;
});
