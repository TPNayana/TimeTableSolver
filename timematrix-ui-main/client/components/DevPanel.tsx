import React, { useMemo, useState } from "react";
import { importDataset, listDatasets, solveDataset, getSolution } from "@/lib/api";

// Backend solution shapes
type BTimeslot = { id: string; dayOfWeek: string; startTime: string; endTime: string };
type BRoom = { id: string; name: string };
type BLesson = {
  id: string;
  subject: string;
  teacher: string;
  studentGroup: string;
  timeslot: string | null;
  room: string | null;
};
type BSolution = {
  name: string;
  timeslots: BTimeslot[];
  rooms: BRoom[];
  lessons: BLesson[];
  score?: string;
  solverStatus?: string;
};

export default function DevPanel() {
  const [datasetId, setDatasetId] = useState<string>("");
  const [jobId, setJobId] = useState<string>("");
  const [score, setScore] = useState<string>("");
  const [status, setStatus] = useState<string>("");

  // NEW: keep the fetched solution in state and render a preview
  const [solution, setSolution] = useState<BSolution | null>(null);

  async function onImportZip(file?: File) {
    try {
      if (!file) {
        setStatus("Choose a ZIP first.");
        return;
      }
      setStatus("Uploading...");
      const res = await importDataset(file);
      setDatasetId(res.datasetId);
      setStatus(`Imported: ${res.datasetId}`);
      setSolution(null);
      setScore("");
      setJobId("");
    } catch (e: any) {
      console.error(e);
      setStatus(e.message || "Import failed");
    }
  }

  async function onList() {
    try {
      setStatus("Listing datasets...");
      const ids = await listDatasets();
      setStatus(`Datasets: ${ids.join(", ") || "(none)"}`);
      if (!datasetId && ids.length > 0) setDatasetId(ids[ids.length - 1]);
    } catch (e: any) {
      console.error(e);
      setStatus(e.message || "List failed");
    }
  }

  async function onSolve() {
    try {
      if (!datasetId) {
        setStatus("Set datasetId first (import or list).");
        return;
      }
      setStatus("Solving started.");
      const r = await solveDataset(datasetId);
      setJobId(r.jobId);
      setStatus(`Solving started. jobId=${r.jobId}`);
      setSolution(null);
      setScore("");
    } catch (e: any) {
      console.error(e);
      setStatus(e.message || "Solve failed");
    }
  }

  async function onGetSolution() {
    try {
      if (!datasetId) {
        setStatus("Set datasetId first.");
        return;
      }
      setStatus("Fetching solution...");
      const sol = (await getSolution(datasetId)) as BSolution;
      console.log("Solution:", sol);
      setScore((sol as any)?.score ?? "");
      setSolution(sol);
      setStatus("Fetched solution. See console for details.");
    } catch (e: any) {
      console.error(e);
      setStatus(e.message || "Fetch solution failed");
    }
  }

  // Build a preview table for scheduled lessons
  const previewRows = useMemo(() => {
    if (!solution) return [];
    const tsMap = new Map(solution.timeslots.map((t) => [t.id, t]));
    const roomMap = new Map(solution.rooms.map((r) => [r.id, r]));
    const dayOrder: Record<string, number> = {
      MONDAY: 1,
      TUESDAY: 2,
      WEDNESDAY: 3,
      THURSDAY: 4,
      FRIDAY: 5,
      SATURDAY: 6,
      SUNDAY: 7,
    };

    const rows = solution.lessons
      .filter((l) => l.timeslot != null && l.room != null)
      .map((l) => {
        const t = tsMap.get(l.timeslot as string);
        const r = roomMap.get(l.room as string);
        return {
          day: t?.dayOfWeek ?? "",
          start: (t?.startTime ?? "").slice(0, 5),
          end: (t?.endTime ?? "").slice(0, 5),
          room: r?.name ?? "",
          teacher: l.teacher,
          group: l.studentGroup,
          subject: l.subject,
        };
      })
      .sort((a, b) => {
        const d = (dayOrder[a.day] || 0) - (dayOrder[b.day] || 0);
        if (d !== 0) return d;
        return a.start.localeCompare(b.start) || a.room.localeCompare(b.room);
      });

    return rows;
  }, [solution]);

  const scheduledCount = previewRows.length;
  const totalLessons = solution?.lessons?.length ?? 0;
  const unscheduledCount = totalLessons > 0 ? totalLessons - scheduledCount : 0;

  return (
    <div style={{ padding: 12, border: "1px solid #2a2a2a", borderRadius: 8, marginBottom: 16 }}>
      <div style={{ fontWeight: 600, marginBottom: 8 }}>Dev Panel (Import → Solve → Get Solution)</div>

      {/* Controls */}
      <div style={{ display: "flex", gap: 8, alignItems: "center", flexWrap: "wrap" }}>
        <input
          type="file"
          accept=".zip,.csv,.xlsx"
          onChange={(e) => onImportZip(e.target.files?.[0] || undefined)}
        />
        <button onClick={onList} style={btn}>List datasets</button>
        <input
          placeholder="datasetId"
          value={datasetId}
          onChange={(e) => setDatasetId(e.target.value)}
          style={input}
        />
        <button onClick={onSolve} style={btn}>Solve</button>
        <button onClick={onGetSolution} style={btn}>Get solution</button>
      </div>

      {/* Status / Job / Score */}
      <div style={{ marginTop: 8, color: "#aaa" }}>
        {status && <div>Status: {status}</div>}
        {jobId && <div>jobId: {jobId}</div>}
        {score && <div>score: {score}</div>}
      </div>

      {/* NEW: Solution Preview */}
      {solution && (
        <div style={{ marginTop: 12 }}>
          <div style={{ marginBottom: 6, fontWeight: 600 }}>
            Preview: scheduled {scheduledCount}/{totalLessons} lessons {unscheduledCount > 0 ? `(unscheduled: ${unscheduledCount})` : ""}
          </div>
          <div style={{ overflowX: "auto" }}>
            <table style={{ width: "100%", borderCollapse: "collapse", fontSize: 13 }}>
              <thead>
                <tr>
                  <th style={th}>Day</th>
                  <th style={th}>Start–End</th>
                  <th style={th}>Room</th>
                  <th style={th}>Teacher</th>
                  <th style={th}>Group</th>
                  <th style={th}>Subject</th>
                </tr>
              </thead>
              <tbody>
                {previewRows.map((row, i) => (
                  <tr key={i}>
                    <td style={td}>{row.day}</td>
                    <td style={td}>{row.start}–{row.end}</td>
                    <td style={td}>{row.room}</td>
                    <td style={td}>{row.teacher}</td>
                    <td style={td}>{row.group}</td>
                    <td style={td}>{row.subject}</td>
                  </tr>
                ))}
                {previewRows.length === 0 && (
                  <tr><td style={td} colSpan={6}>No scheduled lessons yet.</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}

const btn: React.CSSProperties = {
  padding: "6px 10px",
  border: "1px solid #444",
  background: "#222",
  color: "#ddd",
  borderRadius: 6,
  cursor: "pointer",
};

const input: React.CSSProperties = {
  padding: "6px 8px",
  border: "1px solid #444",
  borderRadius: 6,
  minWidth: 320,
  background: "#111",
  color: "#ddd",
};

const th: React.CSSProperties = {
  textAlign: "left",
  borderBottom: "1px solid #333",
  padding: "6px 8px",
  whiteSpace: "nowrap",
};

const td: React.CSSProperties = {
  borderBottom: "1px solid #2a2a2a",
  padding: "6px 8px",
  whiteSpace: "nowrap",
};