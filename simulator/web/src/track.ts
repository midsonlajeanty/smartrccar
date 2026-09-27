interface World {
  x: number;
  y: number;
  heading: number;
  speedCms: number;
  batteryMv: number;
  trail: [number, number][];
  gates: [number, number][];
}

const PADDING_PX = 40;
const MIN_SPAN_M = 12;
const CAR_LENGTH_M = 0.34;
const CAR_WIDTH_M = 0.19;

const INK = "#0a0a0a";
const GRID = "#1e2028";
const TRAIL = "#00e36a";
const GATE = "#ffb000";
const CAR = "#ffffff";

/** Metres to pixels, chosen so the whole run stays on screen. */
interface View {
  scale: number;
  offsetX: number;
  offsetY: number;
}

function fit(world: World, width: number, height: number): View {
  const points = [...world.trail, ...world.gates, [world.x, world.y] as [number, number]];
  let minX = Infinity;
  let maxX = -Infinity;
  let minY = Infinity;
  let maxY = -Infinity;
  for (const [x, y] of points) {
    minX = Math.min(minX, x);
    maxX = Math.max(maxX, x);
    minY = Math.min(minY, y);
    maxY = Math.max(maxY, y);
  }
  const spanX = Math.max(maxX - minX, MIN_SPAN_M);
  const spanY = Math.max(maxY - minY, MIN_SPAN_M);
  const scale = Math.min(
    (width - 2 * PADDING_PX) / spanX,
    (height - 2 * PADDING_PX) / spanY,
  );
  return {
    scale,
    offsetX: width / 2 - ((minX + maxX) / 2) * scale,
    // Screen y grows downwards, the world's does not.
    offsetY: height / 2 + ((minY + maxY) / 2) * scale,
  };
}

function toScreen(view: View, x: number, y: number): [number, number] {
  return [view.offsetX + x * view.scale, view.offsetY - y * view.scale];
}

function drawGrid(context: CanvasRenderingContext2D, view: View, width: number, height: number) {
  context.strokeStyle = GRID;
  context.lineWidth = 1;
  const step = view.scale >= 24 ? 1 : view.scale >= 10 ? 2 : 5;
  const [originX, originY] = toScreen(view, 0, 0);
  for (let x = originX % (step * view.scale); x < width; x += step * view.scale) {
    context.beginPath();
    context.moveTo(x, 0);
    context.lineTo(x, height);
    context.stroke();
  }
  for (let y = originY % (step * view.scale); y < height; y += step * view.scale) {
    context.beginPath();
    context.moveTo(0, y);
    context.lineTo(width, y);
    context.stroke();
  }
}

function drawTrail(context: CanvasRenderingContext2D, view: View, world: World) {
  if (world.trail.length < 2) {
    return;
  }
  context.strokeStyle = TRAIL;
  context.lineWidth = 2;
  context.beginPath();
  world.trail.forEach(([x, y], index) => {
    const [px, py] = toScreen(view, x, y);
    if (index === 0) {
      context.moveTo(px, py);
    } else {
      context.lineTo(px, py);
    }
  });
  context.stroke();
}

function drawGates(context: CanvasRenderingContext2D, view: View, world: World) {
  context.fillStyle = GATE;
  const radius = Math.max(3, view.scale * 0.12);
  for (const [x, y] of world.gates) {
    const [px, py] = toScreen(view, x, y);
    context.beginPath();
    context.arc(px, py, radius, 0, Math.PI * 2);
    context.fill();
  }
}

function drawCar(context: CanvasRenderingContext2D, view: View, world: World) {
  const [px, py] = toScreen(view, world.x, world.y);
  const length = Math.max(10, CAR_LENGTH_M * view.scale);
  const width = Math.max(6, CAR_WIDTH_M * view.scale);

  context.save();
  context.translate(px, py);
  // The world turns anticlockwise, the canvas clockwise.
  context.rotate((-world.heading * Math.PI) / 180);
  context.fillStyle = CAR;
  context.beginPath();
  context.moveTo(length / 2, 0);
  context.lineTo(-length / 2, -width / 2);
  context.lineTo(-length / 2, width / 2);
  context.closePath();
  context.fill();
  context.restore();
}

function render(canvas: HTMLCanvasElement, world: World) {
  const context = canvas.getContext("2d");
  if (context === null) {
    return;
  }
  const ratio = window.devicePixelRatio || 1;
  const width = canvas.clientWidth;
  const height = canvas.clientHeight;
  canvas.width = width * ratio;
  canvas.height = height * ratio;
  context.setTransform(ratio, 0, 0, ratio, 0, 0);

  context.fillStyle = INK;
  context.fillRect(0, 0, width, height);

  const view = fit(world, width, height);
  drawGrid(context, view, width, height);
  drawGates(context, view, world);
  drawTrail(context, view, world);
  drawCar(context, view, world);
}

function travelled(world: World): number {
  let total = 0;
  let previous: [number, number] | undefined;
  for (const point of world.trail) {
    if (previous !== undefined) {
      total += Math.hypot(point[0] - previous[0], point[1] - previous[1]);
    }
    previous = point;
  }
  return total;
}

export interface TrackReadouts {
  pose: HTMLElement;
  speed: HTMLElement;
  distance: HTMLElement;
}

export function mountTrack(canvas: HTMLCanvasElement, readouts: TrackReadouts): void {
  const source = new EventSource("/world");
  source.onmessage = (event) => {
    const world = JSON.parse(event.data) as World;
    render(canvas, world);
    readouts.pose.textContent =
      `${world.x.toFixed(2)} m · ${world.y.toFixed(2)} m · ${world.heading.toFixed(0)}°`;
    readouts.speed.textContent = `${Math.round(world.speedCms * 0.036)} km/h`;
    readouts.distance.textContent = `${travelled(world).toFixed(1)} m`;
  };
}
