(function () {
  const badge = document.getElementById("wasmStatus");
  const term = document.getElementById("terminalOut");
  const statusBadge = document.getElementById("statusBadge");
  const srcEl = document.getElementById("sourceInput");
  const ptrEl = document.getElementById("pointerInput");
  const depthEl = document.getElementById("maxDepth");
  const strictEl = document.getElementById("strictKeys");
  const viewEl = document.getElementById("viewMode");

  const presets = {
    valid: {
      src: '{\n  "architect": "Jinto Josan",\n  "runtime": "Java 25 LTS",\n  "features": ["RFC 8259", "UTF-16 \\uD83D\\uDE80", "RFC 6901"],\n  "strict": true\n}',
      ptr: "/features/1",
      depth: 32,
      strict: "true"
    },
    trailing: {
      src: '{\n  "service": "ast-json-parser",\n  "ports": [8080, 8443,]\n}',
      ptr: "",
      depth: 32,
      strict: "true"
    },
    leadzero: {
      src: '{ "octal_like": 0123 }',
      ptr: "",
      depth: 32,
      strict: "true"
    },
    dupkey: {
      src: '{\n  "role": "reader",\n  "role": "admin"\n}',
      ptr: "/role",
      depth: 32,
      strict: "true"
    },
    depth: {
      src: '[[[[[[[[ "too-deep" ]]]]]]]]',
      ptr: "",
      depth: 4,
      strict: "true"
    }
  };

  document.querySelectorAll("[data-preset]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const p = presets[btn.dataset.preset];
      if (!p) return;
      srcEl.value = p.src;
      ptrEl.value = p.ptr;
      depthEl.value = String(p.depth);
      strictEl.value = p.strict;
      evaluate();
    });
  });

  viewEl.addEventListener("change", evaluate);
  document.getElementById("parseBtn").addEventListener("click", evaluate);

  function evaluate() {
    if (typeof window.jmjDemoDispatch !== "function") return;
    const res = JSON.parse(window.jmjDemoDispatch(JSON.stringify({
      source: srcEl.value,
      pointer: ptrEl.value,
      max_depth: String(depthEl.value || "32"),
      strict_keys: strictEl.value
    })));

    if (!res.valid) {
      statusBadge.textContent = "Syntax Error";
      term.textContent = "JsonSyntaxException:\n  " + res.error;
      document.getElementById("mValid").textContent = "INVALID";
      document.getElementById("mTokens").textContent = "—";
      document.getElementById("mNodes").textContent = "0";
      document.getElementById("mRoot").textContent = "error";
      return;
    }

    statusBadge.textContent = "RFC 8259 Valid";
    document.getElementById("mValid").textContent = "VALID";
    document.getElementById("mTokens").textContent = res.token_count;
    document.getElementById("mNodes").textContent = res.node_count;
    document.getElementById("mRoot").textContent = res.root_type;

    if (viewEl.value === "tokens") {
      term.textContent = "--- Lexer Token Stream ---\n" + res.tokens_trace;
    } else {
      let txt = "--- Sealed AST Tree ---\n" + res.ast_tree;
      if (ptrEl.value) {
        txt += "\n\n--- RFC 6901 Pointer (" + ptrEl.value + ") ---\n" + res.pointer_result;
      }
      term.textContent = txt;
    }
  }

  try {
    if (typeof main === "function") {
      main([]);
    }
    badge.textContent = "TeaVM Java AOT Active";
    badge.classList.add("ready");
    evaluate();
  } catch (err) {
    badge.textContent = "TeaVM Boot Error";
    term.textContent = "Failed to initialize teavm.js: " + err.message;
  }
})();
