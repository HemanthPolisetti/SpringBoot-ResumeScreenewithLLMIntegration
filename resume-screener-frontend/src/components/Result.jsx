import React from "react";

const Result = ({ result }) => {
  if (!result) return null;
  return (
    <div className="result-box">
      <h3>Result</h3>
      <p><strong>Summary:</strong> {result.summary}</p>
      <p><strong>Match Score:</strong> {result.matchScore}%</p>
      {result.suggestions?.length > 0 && (
        <>
          <strong>Suggestions:</strong>
          <ul>
            {result.suggestions.map((s, i) => (
              <li key={i}>{s}</li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
};

export default Result;
