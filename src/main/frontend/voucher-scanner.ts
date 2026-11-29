// Client side of the voucher QR code scanner (VoucherScanView).
// Detected codes are handed to the server side view via @ClientCallable methods.
import QrScanner from 'qr-scanner';

type ScannerHost = HTMLElement & {
  $server: {
    onQrCode(text: string): void;
    onCameraError(message: string): void;
  };
};

let scanner: QrScanner | undefined;

async function start(video: HTMLVideoElement, host: ScannerHost): Promise<void> {
  stop();
  const instance = new QrScanner(
    video,
    (result) => {
      instance.stop();
      host.$server.onQrCode(result.data);
    },
    { preferredCamera: 'environment', highlightScanRegion: true, maxScansPerSecond: 5, returnDetailedScanResult: true },
  );
  scanner = instance;
  try {
    await instance.start();
  } catch (e) {
    host.$server.onCameraError(String(e));
  }
}

async function resume(): Promise<void> {
  await scanner?.start();
}

function stop(): void {
  scanner?.stop();
  scanner?.destroy();
  scanner = undefined;
}

(window as any).mvuVoucherScanner = { start, resume, stop };
