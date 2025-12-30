# Jupyter Notebook Setup for Benchmark Analysis

This guide helps you set up Jupyter with Kotlin kernel to analyze benchmark results.

## Prerequisites

1. **Python 3.x** installed
2. **Jupyter** installed
3. **Kotlin Jupyter Kernel** installed

## Installation Steps

If using Intellij idea application, no additional setup step is required, kotlin-notebook plugin should be available. 
If not then follow the below steps.

### 1. Install Jupyter (if not already installed)

```bash
pip install jupyter
```

Or using conda:
```bash
conda install jupyter
```

### 2. Install Kotlin Jupyter Kernel

The easiest way is using conda:

```bash
conda install -c jetbrains kotlin-jupyter-kernel
```

Alternatively, manual installation:

```bash
# Clone the repository
git clone https://github.com/Kotlin/kotlin-jupyter.git
cd kotlin-jupyter

# Build and install
./gradlew install
```

### 3. Verify Installation

Check if Kotlin kernel is available:

```bash
jupyter kernelspec list
```

You should see `kotlin` in the list.

## Running the Analysis Notebook

### Step 1: Run Benchmarks

First, generate benchmark results:

```bash
# Or run all benchmarks
./gradlew benchmark
```

This creates results at: `build/reports/benchmarks/main/**/main.json`

### Step 2: Launch Jupyter

```bash
jupyter notebook benchmark-analysis.ipynb
```

This opens the notebook in your browser.

### Step 3: Execute Cells

- Click "Run All" to execute all cells
- Or run cells individually with Shift+Enter
