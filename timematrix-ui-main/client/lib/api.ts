// client/lib/api.ts
export const API_BASE =
  (import.meta.env.VITE_API_BASE as string | undefined) || "http://localhost:8080";

async function checkRes(res: Response) {
  if (!res.ok) {
    const text = await res.text().catch(() => "");
    throw new Error(`HTTP ${res.status}: ${text || res.statusText}`);
  }
  return res;
}

export async function listDatasets(): Promise<string[]> {
  const res = await fetch(`${API_BASE}/datasets`, {
    headers: { Accept: "application/json" },
    credentials: "include",
  });
  await checkRes(res);
  return res.json();
}

export async function importDataset(file: File): Promise<{
  datasetId: string;
  fileName: string;
  format: string;
  message: string;
}> {
  const fd = new FormData();
  fd.append("file", file);
  const res = await fetch(`${API_BASE}/import/dataset`, {
    method: "POST",
    body: fd,
    credentials: "include",
  });
  await checkRes(res);
  return res.json();
}

export async function solveDataset(datasetId: string): Promise<{ jobId: string }> {
  const url = `${API_BASE}/solve?datasetId=${encodeURIComponent(datasetId)}`;
  const res = await fetch(url, {
    method: "POST",
    headers: { Accept: "application/json" },
    credentials: "include",
  });
  await checkRes(res);
  return res.json();
}

export async function getSolution(datasetId: string): Promise<any> {
  const url = `${API_BASE}/solution?datasetId=${encodeURIComponent(datasetId)}`;
  const res = await fetch(url, {
    headers: { Accept: "application/json" },
    credentials: "include",
  });
  await checkRes(res);
  return res.json();
}