import { Component, ElementRef, OnDestroy, output, signal, viewChild } from '@angular/core';

/** Webcam capture with file-upload fallback. Emits the photo as a File (or null when cleared). */
@Component({
  selector: 'app-camera-capture',
  styles: [`
    .frame { width: 100%; aspect-ratio: 4 / 3; background: #1d1626; border-radius: 10px; overflow: hidden;
      display: flex; align-items: center; justify-content: center; position: relative; }
    video, img.shot { width: 100%; height: 100%; object-fit: cover; }
    .placeholder { color: #b9aecb; text-align: center; padding: 20px; }
  `],
  template: `
    <div class="stack">
      <div class="frame">
        <video #video autoplay playsinline muted [hidden]="!streaming()"></video>
        @if (previewUrl(); as url) {
          <img class="shot" [src]="url" alt="Captured photo" />
        } @else if (!streaming()) {
          <div class="placeholder">{{ cameraError() || 'No photo yet' }}</div>
        }
      </div>
      <div class="row">
        @if (streaming()) {
          <button type="button" class="btn" (click)="capture()">📸 Capture</button>
          <button type="button" class="btn secondary" (click)="stop()">Cancel</button>
        } @else {
          <button type="button" class="btn secondary" (click)="start()">{{ previewUrl() ? 'Retake with camera' : 'Use camera' }}</button>
          <label class="btn secondary" style="cursor:pointer">
            Upload photo
            <input type="file" accept="image/jpeg,image/png,image/webp" hidden (change)="onFile($event)" />
          </label>
          @if (previewUrl()) {
            <button type="button" class="btn ghost" (click)="clear()">Remove</button>
          }
        }
      </div>
      <canvas #canvas hidden></canvas>
    </div>
  `,
})
export class CameraCapture implements OnDestroy {
  photo = output<File | null>();

  private video = viewChild.required<ElementRef<HTMLVideoElement>>('video');
  private canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');

  readonly streaming = signal(false);
  readonly previewUrl = signal<string | null>(null);
  readonly cameraError = signal('');
  private stream: MediaStream | null = null;

  async start() {
    this.cameraError.set('');
    try {
      this.stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false });
      this.video().nativeElement.srcObject = this.stream;
      this.streaming.set(true);
    } catch {
      this.cameraError.set('Camera not available. Allow camera access or upload a photo instead.');
    }
  }

  capture() {
    const video = this.video().nativeElement;
    const canvas = this.canvas().nativeElement;
    canvas.width = video.videoWidth || 640;
    canvas.height = video.videoHeight || 480;
    canvas.getContext('2d')?.drawImage(video, 0, 0, canvas.width, canvas.height);
    canvas.toBlob(
      (blob) => {
        if (!blob) return;
        this.setFile(new File([blob], `visitor-${Date.now()}.jpg`, { type: 'image/jpeg' }));
        this.stop();
      },
      'image/jpeg',
      0.85,
    );
  }

  onFile(e: Event) {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      this.cameraError.set('Photo is larger than 5 MB.');
      return;
    }
    this.cameraError.set('');
    this.setFile(file);
  }

  clear() {
    this.revoke();
    this.previewUrl.set(null);
    this.photo.emit(null);
  }

  stop() {
    this.stream?.getTracks().forEach((t) => t.stop());
    this.stream = null;
    this.streaming.set(false);
  }

  /** Called by the parent after a successful check-in to reset the widget. */
  reset() {
    this.stop();
    this.clear();
  }

  ngOnDestroy() {
    this.stop();
    this.revoke();
  }

  private setFile(file: File) {
    this.revoke();
    this.previewUrl.set(URL.createObjectURL(file));
    this.photo.emit(file);
  }

  private revoke() {
    const url = this.previewUrl();
    if (url) URL.revokeObjectURL(url);
  }
}
