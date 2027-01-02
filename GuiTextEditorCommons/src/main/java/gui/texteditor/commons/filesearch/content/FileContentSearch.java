package gui.texteditor.commons.filesearch.content;

import various.common.light.i18n.I18n;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;

import org.apache.commons.io.FilenameUtils;

import gui.commons.utils.ntfs.FastFileTree;
import gui.texteditor.commons.filesearch.FileSearchActions;
import gui.texteditor.commons.filesearch.resultview.FileSearchResultViewer;
import gui.texteditor.commons.logsearch.SearchMonitor;
import gui.texteditor.commons.om.SupportedFileTextEditor;
import gui.texteditor.commons.utils.StoppableText;
import resources.GeneralConfig;
import various.common.light.files.EncodingDetector;
import various.common.light.files.FileVarious;
import various.common.light.files.om.FileContentSearchDTO;
import various.common.light.files.om.SearchResult;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.UpdateProgressPanel;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.om.exception.ProgressBarInterruptedException;
import various.common.light.utility.log.SafeLogger;
import various.common.light.utility.string.StringWorker;

public class FileContentSearch {

	public static SafeLogger logger = new SafeLogger(FileContentSearch.class);

	public static final String NEGATION_FILTER = "<>";

	/** Files up to this size are loaded at once and searched with indexOf; bigger ones are streamed line by line */
	private static final int FAST_PATH_MAX_BYTES = 4 * 1024 * 1024;

	private AtomicInteger totalSourcesScanned;
	private List<File> sourceFiles;
	private List<File> rawSources;
	public List<SearchResult> results;
	public FileContentSearchDTO searchDTO;

	public Pattern patternRegex;
	/** Same as patternRegex but ^ and $ match at every line: used to discard files without matches in one pass */
	private Pattern prefilterRegex;
	public boolean useInternalRegex = false;

	public FileSearchActions searchActions;


	FileSearchResultViewer resultViewer;

	/** Lines found after which the search stops; -1 = the configured limit (the command line has none) */
	private long resultLimit = -1;

	String fileEncoding;
	private Charset charset;
	/** Needle as lower/upper case bytes (ASCII-compatible charsets only): lets us discard a file without decoding it */
	private byte[] needleLo;
	private byte[] needleUp;
	private volatile Plan plan;
	/** Regex only: the literal every match must contain, to discard the lines without it before running the expression */
	private Pattern literalLinePattern;
	private final java.util.concurrent.atomic.AtomicLong linesFoundTotal = new java.util.concurrent.atomic.AtomicLong();
	/** Bytes of the files opened by the fast path (for the speed shown by the monitor) */
	private final java.util.concurrent.atomic.AtomicLong bytesRead = new java.util.concurrent.atomic.AtomicLong();
	/** Progress: bytes read so far (block by block, also inside the parts of a big file), files finished, totals (-1 = not known yet) */
	private final java.util.concurrent.atomic.AtomicLong scannedBytes = new java.util.concurrent.atomic.AtomicLong();
	private final java.util.concurrent.atomic.AtomicLong filesDone = new java.util.concurrent.atomic.AtomicLong();
	private volatile long totalBytes = -1, totalFiles = -1;

	/** Bytes read so far */
	public long scannedBytes() {
		return scannedBytes.get();
	}

	/** Files finished so far (streaming search) */
	public long filesDone() {
		return filesDone.get();
	}

	/** Bytes of all the files to search, -1 while unknown (see {@link #countTotals}) */
	public long totalBytes() {
		return totalBytes;
	}

	public long totalFiles() {
		return totalFiles;
	}

	/** Percentage of the bytes read (0-100), -1 when the total is not known */
	public int percentDone() {
		long total = totalBytes;
		if(total < 0)
			return -1;
		return total == 0 ? 100 : (int) Math.min(100, scannedBytes.get() * 100 / total);
	}

	/** Asks the search to stop as soon as possible: what was found until now is kept */
	public void stop() {
		stopSearch.set(true);
	}

	public boolean isStopped() {
		return stopSearch.get();
	}

	/**
	 * Counts files and bytes of the search (same filters) on a background thread, while the search runs: the progress becomes
	 * a percentage when it ends. Only worth it when someone looks at the progress (a few directory reads more).
	 */
	public void countTotals() {
		Thread counter = new Thread(() -> {
			final Pattern[] inclusion = compileWildcards(getInclusionFileFilters(searchDTO.fileFilters));
			final Pattern[] exclusion = compileWildcards(getExclusionFileFilters(searchDTO.fileFilters));
			final long[] sums = new long[2];
			for(File root : rawSources) {
				try {
					FastFileTree.walk(root.toPath(), new SimpleFileVisitor<Path>() {
						@Override
						public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
							if(!(attrs.isRegularFile() || attrs.isSymbolicLink()))
								return FileVisitResult.CONTINUE;
							if(inclusion.length > 0 || exclusion.length > 0) {
								String path = file.toString().replace(File.separatorChar, '/');
								if((inclusion.length > 0 && !matchesAny(path, inclusion)) || (exclusion.length > 0 && matchesAny(path, exclusion)))
									return FileVisitResult.CONTINUE;
							}
							sums[0]++;
							sums[1] += attrs.size();
							return stopSearch.get() ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
						}

						@Override
						public FileVisitResult visitFileFailed(Path file, IOException e) {
							return FileVisitResult.CONTINUE;
						}
					});
				} catch (IOException e) {
					return;
				}
			}
			totalFiles = sums[0];
			totalBytes = sums[1];
		}, "ScreepT-FileContentSearch-count");
		counter.setDaemon(true);
		counter.start();
	}
	private final java.util.concurrent.atomic.AtomicBoolean planSampled = new java.util.concurrent.atomic.AtomicBoolean();
	/** Blocks are cut at line breaks and decoded separately: only valid when a line break is a single byte (UTF-8, ASCII, 8-bit charsets) */
	private boolean asciiCompatible;
	private SearchPerformance performance = SearchPerformance.BALANCED;
	private final java.util.concurrent.ConcurrentHashMap<String, Boolean> binaryByExtension = new java.util.concurrent.ConcurrentHashMap<>();
	private static final ThreadLocal<ByteBuffer> READ_BUFFER = new ThreadLocal<>();
	/** Streaming search only: where the results of a big file go in pieces, so memory does not grow with the matches of one file */
	private static final ThreadLocal<java.util.function.Consumer<SearchResult>> PARTIAL_SINK = new ThreadLocal<>();
	/** Matching lines after which a streaming search hands over the results found so far in the file */
	static final int PARTIAL_LINES = 10_000;
	private static final ThreadLocal<byte[]> HIT_COPY = new ThreadLocal<>();

	LazyProgress updateProgPanel;
	AtomicBoolean stopSearch = new AtomicBoolean();

	public FileContentSearch(FileContentSearchDTO searchDTO, List<File> sources, FileSearchActions searchActions) {

		this.rawSources = sources;
		this.totalSourcesScanned = new AtomicInteger(0);
		this.searchDTO = searchDTO == null ? new FileContentSearchDTO(null) : searchDTO;
		results = new ArrayList<SearchResult>();

		if(this.searchDTO.regex || this.searchDTO.wholeWord) {

			useInternalRegex = true;
			String searchString = this.searchDTO.wholeWord
					? "\\b" + wholeWordBody(this.searchDTO) + "\\b"
					: this.searchDTO.searchString;

			patternRegex = this.searchDTO.matchCase
					? Pattern.compile(searchString)
					: Pattern.compile(searchString, Pattern.CASE_INSENSITIVE);
			prefilterRegex = Pattern.compile(patternRegex.pattern(), patternRegex.flags() | Pattern.MULTILINE);
		}

		fileEncoding = System.getProperty("file.encoding");
		try {
			charset = Charset.forName(fileEncoding);
		} catch (Exception e) {
			charset = Charset.defaultCharset();
		}
		String csName = charset.name().toUpperCase();
		asciiCompatible = csName.equals("UTF-8") || csName.equals("US-ASCII") || csName.startsWith("ISO-8859") || csName.startsWith("WINDOWS-125");
		initBytePrefilter();

		this.searchActions = searchActions != null
				? searchActions
				: new FileSearchActions() {};

	}

	/** Body of a whole word search: the text is literal (every character escaped) unless it is a regex, whose alternatives are grouped */
	private static String wholeWordBody(FileContentSearchDTO dto) {
		String text = dto.searchString;
		if(dto.regex)
			return text.indexOf('|') >= 0 ? "(?:" + text + ")" : text;

		StringBuilder escaped = new StringBuilder(text.length() + 8);
		for(int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if(c < 128 && !Character.isLetterOrDigit(c))
				escaped.append('\\');
			escaped.append(c);
		}
		return escaped.toString();
	}

	public void setPerformance(SearchPerformance performance) {
		this.performance = performance != null ? performance : SearchPerformance.BALANCED;
	}

	/** Lines found after which the search stops: Long.MAX_VALUE = no limit (command line) */
	public void setResultLimit(long limit) {
		this.resultLimit = limit;
	}

	private long resultLimit() {
		return resultLimit >= 0 ? resultLimit : GeneralConfig.MAX_RESULT_FILE_CONTENT_SEARCH;
	}

	/** How the files are searched, for the speed monitor: {@link SearchMonitor#METHOD_BYTES} (byte scan), PREFILTER (regex after a byte scan) or DECODE */
	public int searchMethod() {
		if(needleLo != null)
			return useInternalRegex ? SearchMonitor.METHOD_PREFILTER : SearchMonitor.METHOD_BYTES;
		return SearchMonitor.METHOD_DECODE;
	}

	/** Totals of a {@link #searchStreaming} run */
	public static final class StreamStats {
		public long filesScanned, filesWithMatches, matchingLines, occurrences, bytesScanned;
		public int threads;
		/** Files that could not be searched ("path: reason"): never dropped in silence */
		public final List<String> failures = java.util.Collections.synchronizedList(new ArrayList<String>());
	}

	/**
	 * Search without any window (command line, benchmarks): the folders are walked while their files are already searched,
	 * every file with matches goes to the sink as soon as it is done (any order, called from the worker threads)
	 * and nothing is kept in memory.
	 * @param threads worker threads, 0 = the ones of the performance preset
	 */
	public StreamStats searchStreaming(final java.util.function.Consumer<SearchResult> sink, int threads) throws InterruptedException {
		final StreamStats stats = new StreamStats();
		stats.threads = threads > 0 ? threads : performance.threads(Runtime.getRuntime().availableProcessors());
		final Pattern[] inclusion = compileWildcards(getInclusionFileFilters(searchDTO.fileFilters));
		final Pattern[] exclusion = compileWildcards(getExclusionFileFilters(searchDTO.fileFilters));
		final java.util.concurrent.atomic.AtomicLong files = new java.util.concurrent.atomic.AtomicLong();
		final java.util.concurrent.atomic.AtomicLong bytes = new java.util.concurrent.atomic.AtomicLong();
		final java.util.concurrent.atomic.AtomicLong withMatches = new java.util.concurrent.atomic.AtomicLong();
		final java.util.concurrent.atomic.AtomicLong lines = new java.util.concurrent.atomic.AtomicLong();
		final java.util.concurrent.atomic.AtomicLong occurrences = new java.util.concurrent.atomic.AtomicLong();
		// the walk stays a little ahead of the workers: memory does not grow with the number of files
		final java.util.concurrent.Semaphore inFlight = new java.util.concurrent.Semaphore(stats.threads * 64);
		ExecutorService pool = Executors.newFixedThreadPool(stats.threads, r -> {
			Thread t = new Thread(null, r, "ScreepT-FileContentSearch", StoppableText.REGEX_STACK_BYTES);
			t.setDaemon(true);
			return t;
		});

		try {
			for(File root : rawSources) {
				if(stopSearch.get())
					break;
				try {
					FastFileTree.walk(root.toPath(), new SimpleFileVisitor<Path>() {
						@Override
						public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
							if(!(attrs.isRegularFile() || attrs.isSymbolicLink()))
								return FileVisitResult.CONTINUE;
							if(inclusion.length > 0 || exclusion.length > 0) {
								String path = file.toString().replace(File.separatorChar, '/');
								if((inclusion.length > 0 && !matchesAny(path, inclusion)) || (exclusion.length > 0 && matchesAny(path, exclusion)))
									return FileVisitResult.CONTINUE;
							}
							final long size = attrs.size();
							try {
								inFlight.acquire();
							} catch (InterruptedException e) {
								Thread.currentThread().interrupt();
								return FileVisitResult.TERMINATE;
							}
							pool.execute(() -> {
								final boolean[] found = { false };
								java.util.function.Consumer<SearchResult> emit = r -> {
									found[0] = true;
									lines.addAndGet(r.resultLines.size());
									occurrences.addAndGet(r.getOccurrencesFound());
									sink.accept(r);
								};
								PARTIAL_SINK.set(emit);
								try {
									// a big file is split in parts run by the other threads too: done runs when the last one ends
									scanSourceParts(file.toFile(), size, pool, stats.threads, emit, failure -> {
										files.incrementAndGet();
										filesDone.incrementAndGet();
										bytes.addAndGet(size);
										if(failure != null) {
											stats.failures.add(file + ": " + failure);
											logger.error("Cannot search into " + file, failure);
										} else if(found[0]) {
											withMatches.incrementAndGet();
										}
										inFlight.release();
									});
								} finally {
									PARTIAL_SINK.remove();
								}
							});
							return stopSearch.get() ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
						}

						@Override
						public FileVisitResult visitFileFailed(Path file, IOException e) {
							if(!(e instanceof java.nio.file.NoSuchFileException)) // deleted meanwhile
								stats.failures.add(file + ": " + e);
							return FileVisitResult.CONTINUE;
						}
					});
				} catch (IOException e) {
					stats.failures.add(root + ": " + e);
					logger.error("Cannot walk " + root, e);
				}
			}
		} finally {
			// every file done (the parts of a big file are queued by the workers: the pool cannot be shut down before)
			inFlight.acquire(stats.threads * 64);
			pool.shutdown();
			pool.awaitTermination(Long.MAX_VALUE, TimeUnit.DAYS);
		}

		stats.filesScanned = files.get();
		stats.bytesScanned = bytes.get();
		stats.filesWithMatches = withMatches.get();
		stats.matchingLines = lines.get();
		stats.occurrences = occurrences.get();
		return stats;
	}

	/**
	 * List all files to search into and search them in parallel; results reach the viewer
	 * as soon as they are found (in file order), so the user can start reading while the search goes on.
	 * @return
	 * @throws ProgressBarInterruptedException
	 */
	public List<SearchResult> startSearch(boolean showProgressUpdater) throws ProgressBarInterruptedException{

		logger.debug("Starting search ...");
		final long began = System.nanoTime();
		bytesRead.set(0);
		unreadable.set(0);
		resultViewer = onEdt(() -> newViewer(searchActions, searchDTO));

		logger.debug("Retrieving sources to use ...");
		try {
			this.sourceFiles = retrieveSourceFilesToUse(rawSources, showProgressUpdater);
		} catch (ProgressBarInterruptedException e) {
			SwingUtilities.invokeLater(resultViewer::dispose); // stopped while listing the files: the empty viewer is not needed
			throw e;
		}
		final int nFiles = sourceFiles.size();
		resultViewer.sourceFilesTotal = nFiles;

		updateProgPanel = new LazyProgress(showProgressUpdater, false);

		results = new ArrayList<SearchResult>();
		int occurrencesFound = 0;
		String limitedAdvice = "";
		boolean interrupted = false;

		int nThreads = performance.threads(Runtime.getRuntime().availableProcessors());
		logger.info("Content search with " + performance + ": " + nThreads + " threads, blocks of " + performance.chunkBytes() + " bytes");
		ExecutorService pool = Executors.newFixedThreadPool(nThreads, r -> {
			Thread t = new Thread(null, r, "ScreepT-FileContentSearch", StoppableText.REGEX_STACK_BYTES);
			t.setDaemon(true);
			t.setPriority(performance.threadPriority);
			return t;
		});

		try {
			logger.info("Starting String search into files...");
			List<Future<SearchResult>> futures = new ArrayList<>(nFiles);
			// planner: the sizes are asked only when the files are few (a stat per file costs); big files are split in parts
			final boolean sizesCheap = nFiles <= 4096;
			long sumBytes = 0;
			for(File source : sourceFiles) {
				java.util.concurrent.CompletableFuture<SearchResult> future = new java.util.concurrent.CompletableFuture<>();
				futures.add(future);
				final long knownSize = sizesCheap ? source.length() : -1;
				sumBytes += Math.max(0, knownSize);
				pool.execute(() -> {
					final SearchResult[] merged = { null };
					scanSourceParts(source, knownSize, pool, nThreads, r -> {
						if(merged[0] == null)
							merged[0] = r;
						else
							merged[0].resultLines.putAll(r.resultLines);
					}, failure -> {
						if(failure != null && !stopSearch.get()) { // stopping interrupts the reads
							unreadable.incrementAndGet();
							logger.error("An error occurred while searching into " + source, failure);
						}
						future.complete(merged[0]);
					});
				});
			}

			if(sizesCheap)
				totalBytes = sumBytes;   // the progress goes by bytes: smooth also inside a big file split in parts
			for(int k = 0; k < nFiles; k++) {
				final int index = k;
				// Progress: time based (5 updates a second at most), also while waiting for a big file
				Runnable tick = () -> showProgress(index, nFiles);
				tick.run();
				SearchResult currentResult = awaitResult(futures.get(k), tick);
				if(stopSearch.get() && updateProgPanel.stopRequested()) {
					logger.info("Search interrupted by user");
					interrupted = true;
					break;
				}

				totalSourcesScanned.set(k + 1);
				if(currentResult != null && !currentResult.resultLines.isEmpty()) {
					currentResult.fileScannedTilNow = k + 1;
					searchActions.fileSearchUpdater(currentResult);
					results.add(currentResult);
					resultViewer.queueResult(currentResult);
					occurrencesFound += currentResult.getOccurrencesFound();

					if(occurrencesFound > GeneralConfig.MAX_RESULT_FILE_CONTENT_SEARCH) {
						limitedAdvice = I18n.t("fsearch.there_are_more_results_than_the");
						stopSearch.set(true);
						break;
					}
				}
			}

			logger.debug("Search phase finished, loading results...");

		} catch (Throwable e) {
			logger.error("An error occurred during search!", e);

		} finally {
			stopSearch.set(true);
			pool.shutdownNow();
		}

		if(limitedAdvice.isEmpty() && linesFoundTotal.get() > GeneralConfig.MAX_RESULT_FILE_CONTENT_SEARCH)
			limitedAdvice = I18n.t("fsearch.there_are_more_results_than_the");

		logger.debug("Closing progress bar...");
		updateProgPanel.dispose();

		searchActions.searchCompleted(results);
		resultViewer.unreadable = unreadable.get();
		if(interrupted)
			resultViewer.finishInterrupted(occurrencesFound, sourceFiles.size(), progressPercent(totalSourcesScanned.get(), nFiles));
		else
			resultViewer.finish(occurrencesFound, sourceFiles.size());

		if(interrupted) {
			// cancelled by user: what was found so far stays in the viewer, no popup
			return results;
		}

		// complete searches only: a cut one says nothing about the speed
		if(limitedAdvice.isEmpty()) {
			long matchingLines = 0;
			for(SearchResult r : results)
				matchingLines += r.resultLines.size();
			SearchMonitor.recordFileSearch(System.nanoTime() - began, bytesRead.get(), nFiles, matchingLines, searchMethod(), nThreads,
					searchDTO.regex, searchDTO.matchCase, searchDTO.wholeWord, false);
		}

		// the results window is already in front and shows the totals: a popup only when the results were cut
		if(!limitedAdvice.isEmpty())
			new JOptionHelper(resultViewer).info(GuiUtils.encapsulateInHtml(various.common.light.i18n.I18n.fmt("editor.search_completed_with_b_x_b", occurrencesFound, limitedAdvice)), various.common.light.i18n.I18n.fmt("editor.x_results_found", occurrencesFound));

		logger.info("Finished String search into files");
		logger.debug("Search results: " + results.size());
		return results;
	}

	/**
	 * Waits for a file search keeping an eye on the stop button.
	 * @return the result, or null if empty, failed or stopped (stopSearch is set when the user stops)
	 */
	private long lastProgress;
	/** Files and folders of the window search that could not be read: told with the results */
	private final AtomicInteger unreadable = new AtomicInteger();

	/** Percentage by bytes when the sizes are known (by files otherwise), bytes read and the file being waited for */
	private void showProgress(int k, int nFiles) {
		long now = System.currentTimeMillis();
		if(now - lastProgress <= 200)
			return;
		lastProgress = now;
		int perc = progressPercent(k, nFiles);
		String bytes = totalBytes > 0 ? "  ·  " + gui.commons.frameutils.frame.arch.ToolStyle.size(scannedBytes.get()) + " / "
				+ gui.commons.frameutils.frame.arch.ToolStyle.size(totalBytes) : "";
		updateProgPanel.update(Math.min(99, perc), perc + "%" + bytes + "  ·  " + (k + 1) + "/" + nFiles + ": " + sourceFiles.get(k).getName());
	}

	/** Progress of the window search: by bytes when the sizes are known, by files otherwise */
	private int progressPercent(int filesDoneInOrder, int nFiles) {
		int byBytes = percentDone();
		return byBytes >= 0 ? byBytes : (int) Math.min(100, filesDoneInOrder * 100L / Math.max(1, nFiles));
	}

	/** The tests give one that is never shown */
	FileSearchResultViewer newViewer(FileSearchActions actions, FileContentSearchDTO dto) {
		return new FileSearchResultViewer(false, actions, null, dto);
	}

	private SearchResult awaitResult(Future<SearchResult> future, Runnable tick) {
		while(true) {
			if(updateProgPanel.stopRequested()) {
				stopSearch.set(true);
				return null;
			}
			try {
				return future.get(100, TimeUnit.MILLISECONDS);
			} catch (TimeoutException e) {
				// still working: check stop, show the progress and wait again
				tick.run();
			} catch (ExecutionException e) {
				logger.error("An error occurred while searching", e);
				return null;
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				stopSearch.set(true);
				return null;
			}
		}
	}

	@SuppressWarnings("unchecked")
	private static <T> T onEdt(java.util.concurrent.Callable<T> task) {
		try {
			if(SwingUtilities.isEventDispatchThread())
				return task.call();

			final Object[] box = new Object[1];
			SwingUtilities.invokeAndWait(() -> {
				try {
					box[0] = task.call();
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
			return (T) box[0];
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/**
	 * In case of directories all contained files will be added to list,
	 * In case of files thwy will be directly added to list
	 *
	 * @param rawSources mix of files and directories to search into
	 * @return all the source files to search in (no directories)
	 * @throws ProgressBarInterruptedException
	 */
	private List<File> retrieveSourceFilesToUse(List<File> rawSources, boolean showProgressUpdater) throws ProgressBarInterruptedException {
		List<File> elaboredSources = new ArrayList<>();
		List<File> tempSources = rawSources == null || rawSources.isEmpty()
				? new ArrayList<>()
				: rawSources;

		LazyProgress progress = new LazyProgress(null, true);
		try {
			for(File tempSource : tempSources) {
				if(progress.stopRequested())
					break;

				if(tempSource.isDirectory()) {
					progress.update(0, I18n.t("fsearch.scanning_folder") + tempSource);
					collectFiles(tempSource, elaboredSources, progress, unreadable);
				} else {
					elaboredSources.add(tempSource);
				}
			}

			// binaries are skipped later, inside the parallel scan (no extra serial pass over every file)

			if(!progress.stopRequested() && hasFileFilters()) {
				progress.update(70, I18n.t("fsearch.applying_file_filters"));
				elaboredSources = applyFilters(elaboredSources, searchDTO);
			}

			progress.throwIfStopped();
		} finally {
			progress.dispose();
		}

		return elaboredSources;
	}

	/**
	 * The progress window is created only if the work lasts more than a moment: a fast search must not pay
	 * for building (and showing) a dialog nobody has time to read.
	 */
	private static final class LazyProgress {
		private static final long DELAY_MS = 350;

		private final Boolean barEnabled;
		private final boolean undefinedDuration;
		private final long start = System.currentTimeMillis();
		private UpdateProgressPanel panel;

		/** @param barEnabled null = leave the panel default */
		LazyProgress(Boolean barEnabled, boolean undefinedDuration) {
			this.barEnabled = barEnabled;
			this.undefinedDuration = undefinedDuration;
		}

		void update(int perc, String message) {
			if(panel == null) {
				if(System.currentTimeMillis() - start < DELAY_MS)
					return;
				panel = new UpdateProgressPanel(false);
				panel.skipAskOnClose = true;
				if(barEnabled != null)
					panel.progBarEnabled.set(barEnabled);
				panel.setClosable(true);
				if(undefinedDuration)
					panel.setUndefinedDuration();
			}
			panel.update(perc, message, false);
			panel.adaptWidthToCurrentText(true);
		}

		boolean stopRequested() {
			UpdateProgressPanel p = panel;
			return p != null && p.stopProcess.get();
		}

		void throwIfStopped() throws ProgressBarInterruptedException {
			if(stopRequested()) {
				logger.info("Search interrupted by user");
				panel.forceCloseNExceptionSignal();
			}
		}

		void dispose() {
			if(panel != null)
				UpdateProgressPanel.forceDisposeSafe(panel);
		}
	}

	/** Lists the files of a folder: one directory pass with cached attributes (much faster than File.listFiles + isDirectory), unreadable folders are skipped and counted */
	private static void collectFiles(File dir, List<File> out, LazyProgress progress, AtomicInteger unreadable) {
		final int[] seen = {0};
		try {
			FastFileTree.walk(dir.toPath(), new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
					if(attrs.isRegularFile() || attrs.isSymbolicLink())
						out.add(file.toFile());
					if((++seen[0] & 1023) == 0)
						progress.update(0, I18n.t("fsearch.scanning_folder") + file.getParent());
					return progress.stopRequested() ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult visitFileFailed(Path file, IOException e) {
					if(!(e instanceof java.nio.file.NoSuchFileException)) { // deleted meanwhile
						unreadable.incrementAndGet();
						logger.warn("Cannot read " + file + ": " + e);
					}
					return FileVisitResult.CONTINUE;
				}
			});
		} catch (IOException e) {
			unreadable.incrementAndGet();
			logger.error("Cannot list " + dir, e);
		}
	}

	private boolean hasFileFilters() {
		if(searchDTO.fileFilters == null)
			return false;

		for(String filter : searchDTO.fileFilters) {
			if(filter != null && !removeExclusionFlag(filter).trim().isEmpty())
				return true;
		}

		return false;
	}

	private void initBytePrefilter() {
		String s = searchDTO.searchString;
		if(!asciiCompatible || s == null || s.isEmpty())
			return;

		// for a regex the longest literal piece must be present in every matching line
		String literal = s;
		if(useInternalRegex) {
			literal = patternRegex != null ? extractLiteral(patternRegex.pattern()) : null;
			if(literal == null || literal.length() < 2)
				return;
		}
		if(literal.indexOf((char) 10) >= 0 || literal.indexOf((char) 13) >= 0)
			return;

		boolean ascii = true;
		for(int i = 0; i < literal.length(); i++)
			ascii &= literal.charAt(i) < 128;

		// accents: the same word has other bytes in an ANSI file, so the decoded text is searched (see decode)
		if(ascii && searchDTO.matchCase) {
			needleLo = literal.getBytes(charset);
			needleUp = needleLo;
		} else if(ascii) {
			needleLo = literal.toLowerCase().getBytes(charset);
			needleUp = literal.toUpperCase().getBytes(charset);
			if(needleLo.length != needleUp.length)
				needleLo = needleUp = null;
		}

		if(needleLo != null)
			plan = makePlan(null, 0);

		// regex: the lines of a block that has the literal are checked for it first, the (slow) expression runs only on the ones that have it
		if(needleLo != null && useInternalRegex)
			literalLinePattern = Pattern.compile(Pattern.quote(literal), searchDTO.matchCase ? 0 : Pattern.CASE_INSENSITIVE);
	}

	/** How common a byte is in ordinary text/logs (higher = more common): used to pick the rarest anchor */
	private static int commonness(byte raw) {
		int b = raw & 0xff;
		if(b >= 128)
			return 3;
		char c = Character.toLowerCase((char) b);
		int idx = " etaoinsrhldcumfpgwybvkxjqz".indexOf(c);
		if(idx >= 0)
			return 27 - idx;
		return c >= '0' && c <= '9' ? 14 : c < 32 ? 5 : 10;
	}

	private static final long ONES = 0x0101010101010101L;
	private static final long HIGHS = 0x8080808080808080L;

	/** Which needle bytes are looked for (1 or 2 "anchors", 8 positions per step), chosen by how rare they are */
	private static final class Plan {
		final int k1, k2;          // positions in the needle (k2 = -1: single anchor)
		final long p1, m1, p2, m2; // byte patterns and case masks, replicated on 8 bytes
		/** Needle of 8 bytes or more: its first 8 bytes (lower case) and the case mask of their letters, compared in one go */
		boolean head8;
		long headLo, headMask;

		Plan(int k1, long p1, long m1, int k2, long p2, long m2) {
			this.k1 = k1; this.p1 = p1; this.m1 = m1;
			this.k2 = k2; this.p2 = p2; this.m2 = m2;
		}
	}

	/**
	 * @param hist byte histogram of a sample of the data (null = no sample yet: generic English frequencies)
	 */
	private Plan makePlan(int[] hist, int total) {
		int n = needleLo.length;
		double[] freq = new double[n];
		for(int i = 0; i < n; i++) {
			int lo = needleLo[i] & 0xff, up = needleUp[i] & 0xff;
			if(hist != null && total > 0)
				freq[i] = (double) (hist[lo] + (up != lo ? hist[up] : 0)) / total;
			else
				freq[i] = commonness(needleLo[i]) / 100.0;
		}

		int r1 = 0;
		for(int i = 1; i < n; i++) {
			if(freq[i] < freq[r1])
				r1 = i;
		}

		int r2 = -1;
		if(n > 1 && (hist == null || freq[r1] >= 0.003)) {
			// second anchor: next rarest, preferably not adjacent (neighbouring bytes often co-occur, e.g. "dl" in "handled")
			double best = Double.MAX_VALUE;
			for(int j = 0; j < n; j++) {
				if(j == r1)
					continue;
				double f = freq[j] * (Math.abs(j - r1) >= 2 ? 1.0 : 3.0);
				if(f < best) {
					best = f;
					r2 = j;
				}
			}
		}

		if(r2 >= 0 && r2 < r1) {
			int t = r1;
			r1 = r2;
			r2 = t;
		}

		Plan made = new Plan(r1, anchorPattern(r1), anchorMask(r1), r2, r2 >= 0 ? anchorPattern(r2) : 0, r2 >= 0 ? anchorMask(r2) : 0);
		if(n >= 8) {
			made.head8 = true;
			for(int i = 7; i >= 0; i--) {
				made.headLo = (made.headLo << 8) | (needleLo[i] & 0xffL);
				int b = needleLo[i] & 0xff;
				made.headMask = (made.headMask << 8) | (!searchDTO.matchCase && b >= 'a' && b <= 'z' ? 0x20L : 0L);
			}
		}
		return made;
	}

	private long anchorPattern(int k) {
		return (needleLo[k] & 0xffL) * ONES;
	}

	private long anchorMask(int k) {
		int b = needleLo[k] & 0xff;
		return !searchDTO.matchCase && b >= 'a' && b <= 'z' ? 0x20L * ONES : 0L;
	}

	/** The first block seen by the search tells which bytes are rare in these files: the plan is rebuilt once from it */
	private void samplePlan(ByteBuffer bb, int len) {
		if(len < 4096 || planSampled.get() || !planSampled.compareAndSet(false, true))
			return;

		int[] hist = new int[256];
		int sample = Math.min(len, 128 * 1024);
		for(int i = 0; i < sample; i++)
			hist[bb.get(i) & 0xff]++;
		plan = makePlan(hist, sample);
	}

	/**
	 * First position >= from where the needle (case rules already applied) starts inside bb[0..len), or -1.
	 * The anchor bytes are looked for 8 starting positions per word, 4 words per step (32 positions), then the whole needle is verified.
	 * @param base address of the direct buffer for the unchecked reads, 0 = through the buffer
	 */
	private int indexOfNeedle(ByteBuffer bb, long base, int from, int len) {
		final byte[] lo = needleLo, up = needleUp;
		final int sMax = len - lo.length;   // last possible start
		int s = from;
		if(sMax < s)
			return -1;

		final Plan pl = plan;
		final int k1 = pl.k1, k2 = pl.k2;
		final long p1 = pl.p1, m1 = pl.m1;
		final long p2 = k2 < 0 ? p1 : pl.p2, m2 = k2 < 0 ? m1 : pl.m2;
		final int k2r = k2 < 0 ? k1 : k2;

		if(k2 < 0) {
			// one anchor: 4 loads per 32 starting positions
			for(; s + 31 <= sMax; s += 32) {
				long t0 = cand1(word(bb, base, s + k1), p1, m1);
				long t1 = cand1(word(bb, base, s + 8 + k1), p1, m1);
				long t2 = cand1(word(bb, base, s + 16 + k1), p1, m1);
				long t3 = cand1(word(bb, base, s + 24 + k1), p1, m1);
				if((t0 | t1 | t2 | t3) == 0)
					continue;
				int found = firstVerified(bb, base, s, t0, lo, up);
				if(found < 0) found = firstVerified(bb, base, s + 8, t1, lo, up);
				if(found < 0) found = firstVerified(bb, base, s + 16, t2, lo, up);
				if(found < 0) found = firstVerified(bb, base, s + 24, t3, lo, up);
				if(found >= 0)
					return found;
			}
		}
		// 32 starting positions per step: a step without candidates costs 8 loads and a few operations
		for(; s + 31 <= sMax; s += 32) {
			long t0 = cand(word(bb, base, s + k1), word(bb, base, s + k2r), p1, m1, p2, m2);
			long t1 = cand(word(bb, base, s + 8 + k1), word(bb, base, s + 8 + k2r), p1, m1, p2, m2);
			long t2 = cand(word(bb, base, s + 16 + k1), word(bb, base, s + 16 + k2r), p1, m1, p2, m2);
			long t3 = cand(word(bb, base, s + 24 + k1), word(bb, base, s + 24 + k2r), p1, m1, p2, m2);
			if((t0 | t1 | t2 | t3) == 0)
				continue;
			int found = firstVerified(bb, base, s, t0, lo, up);
			if(found < 0) found = firstVerified(bb, base, s + 8, t1, lo, up);
			if(found < 0) found = firstVerified(bb, base, s + 16, t2, lo, up);
			if(found < 0) found = firstVerified(bb, base, s + 24, t3, lo, up);
			if(found >= 0)
				return found;
		}
		for(; s + 7 <= sMax; s += 8) {
			int found = firstVerified(bb, base, s, cand(word(bb, base, s + k1), word(bb, base, s + k2r), p1, m1, p2, m2), lo, up);
			if(found >= 0)
				return found;
		}
		for(; s <= sMax; s++) {
			if(verifyAt(bb, base, s, lo, up))
				return s;
		}
		return -1;
	}

	private static long cand1(long w, long p, long m) {
		long x = (w | m) ^ p;
		return (x - ONES) & ~x & HIGHS;
	}

	/** High bit of every byte lane where both anchors match (a lane after a borrow may be a false candidate: the verification sorts it out) */
	private static long cand(long w1, long w2, long p1, long m1, long p2, long m2) {
		long x1 = (w1 | m1) ^ p1;
		long x2 = (w2 | m2) ^ p2;
		return (x1 - ONES) & ~x1 & (x2 - ONES) & ~x2 & HIGHS;
	}

	private int firstVerified(ByteBuffer bb, long base, int s, long t, byte[] lo, byte[] up) {
		while(t != 0) {
			int start = s + (Long.numberOfTrailingZeros(t) >>> 3);
			if(verifyAt(bb, base, start, lo, up))
				return start;
			t &= t - 1;
		}
		return -1;
	}

	private boolean verifyAt(ByteBuffer bb, long base, int pos, byte[] lo, byte[] up) {
		int j = 0;
		final Plan pl = plan;
		if(base != 0 && pl.head8) {
			// the first 8 bytes in one comparison (letters folded to lower case when the case does not matter)
			if(((UNSAFE.getLong(base + pos) | pl.headMask) ^ pl.headLo) != 0)
				return false;
			j = 8;
		}
		for(; j < lo.length; j++) {
			byte d = base != 0 ? UNSAFE.getByte(base + pos + j) : bb.get(pos + j);
			if(d != lo[j] && d != up[j])
				return false;
		}
		return true;
	}

	/** 8 bytes at i, little endian: an unchecked read of the direct buffer when available (the callers stay inside the filled part) */
	private static long word(ByteBuffer bb, long base, int i) {
		return base != 0 ? UNSAFE.getLong(base + i) : bb.getLong(i);
	}

	// ------------------------------------------------------------------ unchecked access to the direct buffers (JVM 8 to 21)

	private static final sun.misc.Unsafe UNSAFE;
	private static final long ADDRESS_FIELD;
	static {
		sun.misc.Unsafe unsafe = null;
		long offset = 0;
		try {
			if(ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN && !Boolean.getBoolean("screept.search.noUnsafe")) {
				java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
				f.setAccessible(true);
				unsafe = (sun.misc.Unsafe) f.get(null);
				offset = unsafe.objectFieldOffset(java.nio.Buffer.class.getDeclaredField("address"));
				// self check: what the buffer wrote must be what the address reads
				ByteBuffer probe = ByteBuffer.allocateDirect(16).order(ByteOrder.LITTLE_ENDIAN);
				probe.putLong(8, 0x1122334455667788L);
				long address = unsafe.getLong(probe, offset);
				if(address == 0 || unsafe.getLong(address + 8) != 0x1122334455667788L)
					unsafe = null;
			}
		} catch (Throwable e) {
			unsafe = null; // not available on this JVM: the buffers are read with their checked methods
		}
		UNSAFE = unsafe;
		ADDRESS_FIELD = offset;
	}

	/** Address of a direct buffer for {@link #word}, or 0 when the checked reads must be used */
	private static long addressOf(ByteBuffer bb) {
		return UNSAFE != null && bb.isDirect() ? UNSAFE.getLong(bb, ADDRESS_FIELD) : 0;
	}

	/**
	 * Longest run of plain characters that every match of the regex must contain, or null when unsure
	 * (alternations and groups are not analysed). "foo\\d+bar" gives "foo", "\\bword\\b" gives "word".
	 */
	static String extractLiteral(String regex) {
		if(regex == null || regex.indexOf('|') >= 0 || regex.indexOf('(') >= 0)
			return null;

		String best = "";
		StringBuilder run = new StringBuilder();
		int i = 0, len = regex.length();
		while(i < len) {
			char c = regex.charAt(i);
			if(c == '\\') {
				if(i + 1 >= len)
					return null;
				char e = regex.charAt(i + 1);
				if(Character.isLetterOrDigit(e)) {
					// \d \w \b \n \1 ...: not a plain character
					best = longer(best, run);
					run.setLength(0);
				} else {
					run.append(e);
				}
				i += 2;
				continue;
			}
			if(c == '[') {
				best = longer(best, run);
				run.setLength(0);
				int depth = 1;
				i++;
				while(i < len && depth > 0) {
					char d = regex.charAt(i);
					if(d == '\\')
						i++;
					else if(d == '[')
						depth++;
					else if(d == ']')
						depth--;
					i++;
				}
				continue;
			}
			if(c == '*' || c == '?' || c == '{') {
				// the previous character may be missing
				if(run.length() > 0)
					run.setLength(run.length() - 1);
				best = longer(best, run);
				run.setLength(0);
				if(c == '{') {
					int close = regex.indexOf('}', i);
					if(close < 0)
						return null;
					i = close;
				}
				i++;
				continue;
			}
			if(c == '+' || c == '.' || c == '^' || c == '$' || c == ')') {
				best = longer(best, run);
				run.setLength(0);
				i++;
				continue;
			}
			run.append(c);
			i++;
		}
		best = longer(best, run);
		return best.isEmpty() ? null : best;
	}

	private static String longer(String best, StringBuilder run) {
		return run.length() > best.length() ? run.toString() : best;
	}

	/** Runs on the pool: one file, binaries skipped. A file that cannot be read is an error, not a file without matches */
	private SearchResult scanSource(File source) throws IOException, ProgressBarInterruptedException {
		if(stopSearch.get() || (!searchDTO.binariesIncluded && isBinary(source)))
			return null;

		try {
			SearchResult result = searchIntoFileFast(source);
			result.reorderByLine();
			return result;
		} catch (IOException e) {
			if(!source.exists()) // deleted meanwhile
				return null;
			throw e;
		}
	}

	/** The type is decided by the extension: asked once per extension (the OS lookup is slow), not once per file */
	private boolean isBinary(File source) {
		String ext = FilenameUtils.getExtension(source.getName()).trim().toLowerCase();
		if(ext.isEmpty())
			return false;

		Boolean binary = binaryByExtension.get(ext);
		if(binary == null) {
			try {
				binary = FileVarious.isBinaryFile(source);
			} catch (IOException e) {
				logger.error("Cannot check if " + source + " is binary or not", e);
				binary = true;
			}
			binaryByExtension.put(ext, binary);
		}

		return binary && !SupportedFileTextEditor.isSupported(source);
	}

	private static final int MAX_LINE_BYTES = 64 * 1024 * 1024;
	private static final int SNIFF_BYTES = 8000;
	private static final byte NL = 10;
	private static final byte CR = 13;

	/** Per thread: direct buffer the file is read into (no copy through the Java heap), and a heap copy used only for blocks with matches */
	private static ByteBuffer newBlockBuffer(int capacity) {
		return ByteBuffer.allocateDirect(capacity).order(ByteOrder.LITTLE_ENDIAN);
	}

	/**
	 * The file is read block by block (small files in one go) and every block is discarded with a byte search
	 * when it has no match: only blocks with matches pay the decoding and per-line work.
	 */
	private SearchResult searchIntoFileFast(File source) throws IOException, ProgressBarInterruptedException {
		if(source == null || !asciiCompatible)
			return searchIntoFile(source, searchDTO, null);
		if(!searchable())
			return emptyResult(source);

		FileInputStream in;
		try {
			in = new FileInputStream(source);
		} catch (java.io.FileNotFoundException e) {
			if(source.isDirectory())
				return emptyResult(source);
			return searchIntoFile(source, searchDTO, null); // reports the real problem
		}
		try {
			FileChannel channel = in.getChannel();
			long size = channel.size();
			bytesRead.addAndGet(size);
			return scanRange(source, channel, 0, size, PARTIAL_SINK.get(), false).result;
		} finally {
			in.close();
		}
	}

	private SearchResult emptyResult(File source) {
		SearchResult result = new SearchResult(source);
		result.searchString = searchDTO.searchString;
		return result;
	}

	/** False when no line can match (empty text, or a plain text with a line break) */
	private boolean searchable() {
		String search = searchDTO.searchString;
		if(search == null || search.isEmpty())
			return false;
		// a single line can never contain a line break
		return useInternalRegex || (search.indexOf((char) 10) < 0 && search.indexOf((char) 13) < 0);
	}

	/** Matches of a part of a file, line numbers counted from its start, and the line feeds in it */
	private static final class RangeResult {
		SearchResult result;
		long newlines;
	}

	/**
	 * Searches bytes [from, to) of the file: from is the start of a line, to the end of one (or of the file).
	 * @param partial where results go in pieces while the range is read (null: all at the end)
	 * @param countAll true = line feeds of the last block counted too (a part of a split file needs its total)
	 */
	private RangeResult scanRange(File source, FileChannel channel, long from, long to, java.util.function.Consumer<SearchResult> partial,
			boolean countAll) throws IOException {
		RangeResult range = new RangeResult();
		SearchResult result = emptyResult(source);
		range.result = result;
		long length = to - from;

		int chunk = performance.chunkBytes();
		int wanted = (int) Math.max(64 * 1024, Math.min(length, chunk));
		ByteBuffer bb = READ_BUFFER.get();
		if(bb == null || bb.capacity() < wanted) {
			bb = newBlockBuffer(wanted);
			READ_BUFFER.set(bb);
		}
		bb.clear();

		long totalRead = 0;
		long lineBase = 0;     // lines before the start of the block
		boolean eof = length <= 0;
		boolean sniffed = searchDTO.binariesIncluded || from > 0;
		int prevLines = 0;

		while(true) {
			// fill the buffer (the part after the bytes carried over from the previous block)
			int capacity = bb.capacity();
			while(!eof && bb.position() < capacity) {
				bb.limit((int) Math.min(capacity, bb.position() + (length - totalRead)));
				int r = channel.read(bb, from + totalRead);
				bb.limit(capacity);
				if(r < 0) {
					eof = true;
				} else {
					totalRead += r;
					scannedBytes.addAndGet(r);
					if(totalRead >= length)
						eof = true;
				}
			}
			int filled = bb.position();

			if(from == 0 && totalRead == filled && isUtf16(bb, filled)) {
				range.result = searchIntoFile(source, "UTF-16", searchDTO);
				if(linesFoundTotal.addAndGet(range.result.resultLines.size()) > resultLimit())
					stopSearch.set(true);
				return range;
			}

			// content based binary check (NUL bytes at the start), like grep and ripgrep: skips .git objects, archives, images...
			if(!sniffed) {
				sniffed = true;
				for(int i = Math.min(filled, SNIFF_BYTES) - 1; i >= 0; i--) {
					if(bb.get(i) == 0)
						return range;
				}
			}

			int end = filled;
			if(!eof) {
				end = lastNewline(bb, filled) + 1;
				if(end == 0) {
					// a line longer than the block: make room (up to a limit)
					if(capacity < MAX_LINE_BYTES) {
						ByteBuffer bigger = newBlockBuffer(capacity * 2);
						bb.flip();
						bigger.put(bb);
						bb = bigger;
						READ_BUFFER.set(bb);
						continue;
					}
					end = filled;
				}
			}

			lineBase = searchBlock(bb, end, result, lineBase, eof && !countAll);

			int linesNow = result.resultLines.size();
			if(linesFoundTotal.addAndGet(linesNow - prevLines) > resultLimit())
				stopSearch.set(true);
			prevLines = linesNow;

			if(partial != null && linesNow >= PARTIAL_LINES && !eof) {
				result.reorderByLine();
				partial.accept(result);
				result = emptyResult(source);
				range.result = result;
				prevLines = 0;
			}

			if(eof || stopSearch.get())
				break;

			// keep the unfinished last line for the next block
			bb.limit(filled);
			bb.position(end);
			bb.compact();
		}
		range.newlines = lineBase;
		return range;
	}

	/** The NUL bytes of a UTF-16 text are not binary content */
	private static boolean isUtf16(ByteBuffer bb, int filled) {
		byte[] head = new byte[Math.max(0, Math.min(4, filled))];
		for(int i = 0; i < head.length; i++)
			head[i] = bb.get(i);
		return EncodingDetector.isUtf16(head, head.length);
	}

	private String decode(byte[] bytes, int length) {
		return StandardCharsets.UTF_8.equals(charset) ? EncodingDetector.decode(bytes, 0, length) : new String(bytes, 0, length, charset);
	}

	private static int lastNewline(ByteBuffer bb, int len) {
		for(int i = len - 1; i >= 0; i--) {
			if(bb.get(i) == NL)
				return i;
		}
		return -1;
	}

	private static final long NLS = 0x0A0A0A0A0A0A0A0AL, LOW7 = 0x7F7F7F7F7F7F7F7FL;

	/** Exact count of line feeds in bb[from..len): one counter per byte lane, 32 bytes per step, folded every 255 steps */
	private static long countNewlines(ByteBuffer bb, long base, int from, int len) {
		long total = 0;
		int i = from;
		while(i + 32 <= len) {
			long acc = 0;
			int stop = Math.min(len - 31, i + 255 * 32);
			for(; i < stop; i += 32) {
				long a0 = word(bb, base, i) ^ NLS, a1 = word(bb, base, i + 8) ^ NLS, a2 = word(bb, base, i + 16) ^ NLS, a3 = word(bb, base, i + 24) ^ NLS;
				acc += ((~(((a0 & LOW7) + LOW7) | a0) & HIGHS) >>> 7) + ((~(((a1 & LOW7) + LOW7) | a1) & HIGHS) >>> 7)
						+ ((~(((a2 & LOW7) + LOW7) | a2) & HIGHS) >>> 7) + ((~(((a3 & LOW7) + LOW7) | a3) & HIGHS) >>> 7);
			}
			// every lane holds up to 4 * 255: summed in 16 bit lanes
			total += ((acc & 0x00FF00FF00FF00FFL) + ((acc >>> 8) & 0x00FF00FF00FF00FFL)) * 0x0001000100010001L >>> 48;
		}
		for(; i < len; i++) {
			if(bb.get(i) == NL)
				total++;
		}
		return total;
	}

	/**
	 * @param last true = the line feeds of this block are not needed (last block of the file)
	 * @return lines before the next block
	 */
	private long searchBlock(ByteBuffer bb, int len, SearchResult result, long lineBase, boolean last) {
		long base = addressOf(bb);
		if(needleLo != null)
			samplePlan(bb, len);
		if(needleLo != null && !useInternalRegex) {
			// plain text: matches are located on the bytes, only the lines that contain them are decoded; the line feeds are counted once
			return searchBlockPlain(bb, base, len, result, lineBase, last);

		} else if(needleLo != null && patternRegex != null) {
			// regex or whole word with a literal: only the lines that contain the literal are decoded and given to the expression
			return searchBlockRegexLines(bb, base, len, result, lineBase, last);

		} else if(needleLo == null || indexOfNeedle(bb, base, 0, len) >= 0) {
			byte[] copy = HIT_COPY.get();
			if(copy == null || copy.length < len) {
				copy = new byte[len];
				HIT_COPY.set(copy);
			}
			ByteBuffer view = bb.duplicate();
			view.limit(len);
			view.position(0);
			view.get(copy, 0, len);
			searchText(decode(copy, len), result, (int) lineBase);
		}

		// counted while the block is still in the CPU cache: cheaper than reading the file again later
		return last ? lineBase : lineBase + countNewlines(bb, base, 0, len);
	}

	/** @return lines before the next block (lineBase when last) */
	private long searchBlockPlain(ByteBuffer bb, long base, int len, SearchResult result, long lineBase, boolean last) {
		int pos = indexOfNeedle(bb, base, 0, len);
		if(pos < 0)
			return last ? lineBase : lineBase + countNewlines(bb, base, 0, len);

		final int searchLength = searchDTO.searchString.length();
		long line = lineBase + 1;   // number of the line that starts at countedUpTo
		int countedUpTo = 0;

		while(pos >= 0) {
			int lineStart = pos;
			while(lineStart > 0 && bb.get(lineStart - 1) != NL)
				lineStart--;
			int lineEnd = pos;
			while(lineEnd < len && bb.get(lineEnd) != NL)
				lineEnd++;

			if(lineStart > countedUpTo) {
				line += countNewlines(bb, base, countedUpTo, lineStart);
				countedUpTo = lineStart;
			}

			int textEnd = lineEnd > lineStart && bb.get(lineEnd - 1) == CR ? lineEnd - 1 : lineEnd;
			int textLength = textEnd - lineStart;
			byte[] copy = HIT_COPY.get();
			if(copy == null || copy.length < textLength) {
				copy = new byte[Math.max(textLength, 1024)];
				HIT_COPY.set(copy);
			}
			ByteBuffer view = bb.duplicate();
			view.limit(textEnd);
			view.position(lineStart);
			view.get(copy, 0, textLength);
			String text = decode(copy, textLength);
			boolean oneBytePerChar = text.length() == textLength;

			// every match of this line (they may overlap)
			while(pos >= 0 && pos < lineEnd) {
				int charStart = oneBytePerChar ? pos - lineStart : new String(copy, 0, pos - lineStart, charset).length();
				result.addMatch((int) line, charStart, charStart + searchLength, text);
				pos = indexOfNeedle(bb, base, pos + 1, len);
			}
		}
		// line - 1 = lines before countedUpTo; the rest of the block is counted from there
		return last ? lineBase : (line - 1) + countNewlines(bb, base, countedUpTo, len);
	}

	/**
	 * Every match of the expression contains the literal: the lines without it are never decoded, the others are decoded
	 * one by one and the expression runs on each of them (same results as running it line by line on the whole block).
	 * @return lines before the next block (lineBase when last)
	 */
	private long searchBlockRegexLines(ByteBuffer bb, long base, int len, SearchResult result, long lineBase, boolean last) {
		int pos = indexOfNeedle(bb, base, 0, len);
		if(pos < 0)
			return last ? lineBase : lineBase + countNewlines(bb, base, 0, len);

		long line = lineBase + 1;   // number of the line that starts at countedUpTo
		int countedUpTo = 0;
		Matcher matcher = null;
		while(pos >= 0) {
			int lineStart = pos;
			while(lineStart > 0 && bb.get(lineStart - 1) != NL)
				lineStart--;
			int lineEnd = pos;
			while(lineEnd < len && bb.get(lineEnd) != NL)
				lineEnd++;

			if(lineStart > countedUpTo) {
				line += countNewlines(bb, base, countedUpTo, lineStart);
				countedUpTo = lineStart;
			}

			int textEnd = lineEnd > lineStart && bb.get(lineEnd - 1) == CR ? lineEnd - 1 : lineEnd;
			int textLength = textEnd - lineStart;
			byte[] copy = HIT_COPY.get();
			if(copy == null || copy.length < textLength) {
				copy = new byte[Math.max(textLength, 1024)];
				HIT_COPY.set(copy);
			}
			ByteBuffer view = bb.duplicate();
			view.limit(textEnd);
			view.position(lineStart);
			view.get(copy, 0, textLength);
			String text = decode(copy, textLength);

			matcher = matcher == null ? patternRegex.matcher(stoppable(text)) : matcher.reset(stoppable(text));
			try {
				while(matcher.find())
					result.addMatch((int) line, matcher.start(), matcher.end(), text);
			} catch (StackOverflowError e) {
				logTooDeep(line, result);
			} catch (StoppableText.Stopped e) {
				return 0; // what was found so far stays
			}

			pos = lineEnd < len ? indexOfNeedle(bb, base, lineEnd + 1, len) : -1;
		}
		return last ? lineBase : (line - 1) + countNewlines(bb, base, countedUpTo, len);
	}

	// ------------------------------------------------------------------ big files: parts searched in parallel

	/** Files from this size up are split in parts searched at the same time by several threads (ripgrep reads each file with one) */
	static final long SPLIT_MIN_BYTES = Long.getLong("screept.search.splitMinMB", 16) << 20;
	/** From this size a file is split even when the other threads have work: it would be the last one to finish */
	static final long SPLIT_ALWAYS_BYTES = Long.getLong("screept.search.splitAlwaysMB", 256) << 20;
	private static final long PART_MIN_BYTES = Long.getLong("screept.search.partMinMB", 4) << 20, PART_MAX_BYTES = Long.getLong("screept.search.partMaxMB", 32) << 20;

	/** Tests only: split every file from this size in parts of this size */
	private long splitMinBytes = SPLIT_MIN_BYTES, forcedPartBytes;

	void forceSplit(long fromBytes, long partBytes) {
		this.splitMinBytes = fromBytes;
		this.forcedPartBytes = partBytes;
	}

	/** Bytes of one part: enough parts for every thread, never so small that opening and line counting cost more than they give */
	private long partBytes(long size, int threads) {
		if(forcedPartBytes > 0)
			return forcedPartBytes;
		long part = size / Math.max(1, threads * 4L);
		return Math.max(PART_MIN_BYTES, Math.min(PART_MAX_BYTES, part));
	}

	/**
	 * Runs on the pool, never waits (the size comes from the folder walk, free): a small file is searched here; a big one is split in parts queued on the same pool,
	 * whose results reach {@code piece} in file order with the right line numbers; {@code done} runs once at the end.
	 * Plain or regex search of an ASCII compatible file only (the parts are cut at line feeds).
	 */
	private void scanSourceParts(File source, long knownSize, java.util.concurrent.Executor pool, int threads, java.util.function.Consumer<SearchResult> piece,
			java.util.function.Consumer<Throwable> done) {
		if(stopSearch.get()) {
			done.accept(null);
			return;
		}
		long size = asciiCompatible && searchable() ? knownSize : -1;   // -1: size unknown (not asked: a stat per file costs), not split
		// planner: splitting costs a little, so a file is split only when the queue is too short to keep every thread busy
		// (few files) or when it is so big that it would keep one thread working long after the others
		boolean busy = pool instanceof java.util.concurrent.ThreadPoolExecutor && ((java.util.concurrent.ThreadPoolExecutor) pool).getQueue().size() >= threads;
		boolean split = size >= splitMinBytes && (!busy || size >= SPLIT_ALWAYS_BYTES || forcedPartBytes > 0) && threads > 1;
		if(!split || (!searchDTO.binariesIncluded && isBinary(source))) {
			try {
				SearchResult result = scanSource(source);
				if(result != null && !result.resultLines.isEmpty())
					piece.accept(result);
				done.accept(null);
			} catch (Throwable e) {
				done.accept(e);
			}
			return;
		}

		try {
			SplitJob job = new SplitJob(source, size, partBytes(size, threads), piece, done);
			if(job.utf16) { // read in one piece
				SearchResult result = scanSource(source);
				if(result != null && !result.resultLines.isEmpty())
					piece.accept(result);
				done.accept(null);
				return;
			}
			if(job.binary) {
				done.accept(null);
				return;
			}
			bytesRead.addAndGet(size);
			for(int k = 1; k < job.parts(); k++) {
				final int part = k;
				pool.execute(() -> job.run(part));
			}
			job.run(0);
		} catch (Throwable e) {
			done.accept(e);
		}
	}

	/** One big file split in parts: each part owns the lines that start inside it; results are handed over in order */
	private final class SplitJob {
		final File source;
		final long[] bounds;   // part k = [bounds[k], bounds[k + 1]), cut right after a line feed
		final SearchResult[] results;
		final long[] newlines;
		final boolean[] finished;
		final java.util.function.Consumer<SearchResult> piece;
		final java.util.function.Consumer<Throwable> done;
		boolean binary;
		boolean utf16;
		private int next;
		private long lineBase;
		private Throwable failure;

		SplitJob(File source, long size, long partBytes, java.util.function.Consumer<SearchResult> piece, java.util.function.Consumer<Throwable> done)
				throws IOException {
			this.source = source;
			this.piece = piece;
			this.done = done;
			int n = (int) Math.max(1, (size + partBytes - 1) / partBytes);
			bounds = new long[n + 1];
			try (FileInputStream in = new FileInputStream(source)) {
				FileChannel channel = in.getChannel();
				ByteBuffer head = ByteBuffer.allocate(4);
				utf16 = isUtf16(head, channel.read(head, 0));
				binary = !searchDTO.binariesIncluded && startsWithBinary(channel);
				for(int k = 1; k < n; k++)
					bounds[k] = Math.max(bounds[k - 1], lineStartAfter(channel, k * partBytes, size));
			}
			bounds[n] = size;
			results = new SearchResult[n];
			newlines = new long[n];
			finished = new boolean[n];
		}

		int parts() {
			return results.length;
		}

		void run(int k) {
			try {
				if(!stopSearch.get() && bounds[k + 1] > bounds[k]) {
					try (FileInputStream in = new FileInputStream(source)) {
						RangeResult r = scanRange(source, in.getChannel(), bounds[k], bounds[k + 1], null, true);
						results[k] = r.result;
						newlines[k] = r.newlines;
					}
				}
			} catch (Throwable e) {
				synchronized(this) {
					if(failure == null)
						failure = e;
				}
			}
			finish(k);
		}

		/** Hands over every part that is complete and whose previous parts are all complete */
		private synchronized void finish(int k) {
			finished[k] = true;
			while(next < results.length && finished[next]) {
				SearchResult r = results[next];
				results[next] = null;
				if(r != null && !r.resultLines.isEmpty() && failure == null)
					piece.accept(shift(r, lineBase));
				lineBase += newlines[next];
				next++;
			}
			if(next == results.length)
				done.accept(failure);
		}
	}

	/** The same matches with the line numbers moved down by {@code lines} */
	private static SearchResult shift(SearchResult r, long lines) {
		SearchResult moved = new SearchResult(r.ownerFile);
		moved.searchString = r.searchString;
		java.util.TreeMap<Integer, ArrayList<SearchResult.Match>> map = new java.util.TreeMap<>();
		for(java.util.Map.Entry<Integer, ArrayList<SearchResult.Match>> e : r.resultLines.entrySet())
			map.put((int) (e.getKey() + lines), e.getValue());
		moved.resultLines = map;
		return moved;
	}

	/** Position right after the first line feed at or after pos - 1: the start of the first line that starts at or after pos */
	private static long lineStartAfter(FileChannel channel, long pos, long size) throws IOException {
		if(pos <= 0)
			return 0;
		ByteBuffer small = ByteBuffer.allocate(64 * 1024);
		long at = pos - 1;
		while(at < size) {
			small.clear();
			int r = channel.read(small, at);
			if(r <= 0)
				break;
			for(int i = 0; i < r; i++) {
				if(small.get(i) == NL)
					return at + i + 1;
			}
			at += r;
		}
		return size;
	}

	/** NUL bytes at the start of the file (binary content), like the check of the first block */
	private static boolean startsWithBinary(FileChannel channel) throws IOException {
		ByteBuffer head = ByteBuffer.allocate(SNIFF_BYTES);
		int r = channel.read(head, 0);
		for(int i = 0; i < r; i++) {
			if(head.get(i) == 0)
				return true;
		}
		return false;
	}

	/** Searches a decoded block; lineOffset = lines before it */
	private void searchText(String content, SearchResult result, int lineOffset) {
		String search = searchDTO.searchString;

		if(useInternalRegex && patternRegex != null) {
			// with a literal the lines are gated by it (cheap): the whole-block pass of the expression is only for expressions without one
			if(literalLinePattern != null || mayMatch(content))
				searchContentByLines(content, result, lineOffset);
			return;
		}

		String needle = searchDTO.matchCase ? search : search.toLowerCase();
		String hay = searchDTO.matchCase ? content : content.toLowerCase();
		if(hay.length() != content.length()) {
			// lower case changed the length (rare characters): positions would shift
			searchContentByLines(content, result, lineOffset);
			return;
		}

		int idx = hay.indexOf(needle);
		if(idx < 0)
			return;

		int nlen = needle.length();
		int line = lineOffset + 1;
		int lineStart = 0;
		int lineEnd = lineEndOf(content, 0);
		String lineText = null;
		while(idx >= 0) {
			while(idx > lineEnd) {
				line++;
				lineStart = lineEnd + 1;
				lineEnd = lineEndOf(content, lineStart);
				lineText = null;
			}
			if(lineText == null) {
				int e = lineEnd > lineStart && content.charAt(lineEnd - 1) == (char) 13 ? lineEnd - 1 : lineEnd;
				lineText = content.substring(lineStart, e);
			}
			result.addMatch(line, idx - lineStart, idx - lineStart + nlen, lineText);
			idx = hay.indexOf(needle, idx + 1);
		}
	}

	/** Read by an expression: the stop button works also in the middle of one that would never end */
	private CharSequence stoppable(String text) {
		return new StoppableText(text, stopSearch::get);
	}

	private boolean mayMatch(String content) {
		try {
			return prefilterRegex.matcher(stoppable(content)).find();
		} catch (StackOverflowError e) {
			return true; // a line too long for the expression: the others are looked at one by one
		} catch (StoppableText.Stopped e) {
			return false;
		}
	}

	private static void logTooDeep(long line, SearchResult result) {
		logger.warn("Line " + line + " is too long for this expression: " + result.ownerFile);
	}

	private static int lineEndOf(String content, int from) {
		int p = content.indexOf((char) 10, from);
		return p < 0 ? content.length() : p;
	}

	private void searchContentByLines(String content, SearchResult result, int lineOffset) {
		int len = content.length();
		int start = 0;
		int line = lineOffset + 1;

		if(useInternalRegex && patternRegex != null) {
			// one matcher moved line by line: no copy of the lines without matches
			Matcher matcher = patternRegex.matcher(stoppable(content));
			Matcher literalMatcher = literalLinePattern != null ? literalLinePattern.matcher(content) : null;
			while(start < len) {
				int end = lineEndOf(content, start);
				int e = end > start && content.charAt(end - 1) == (char) 13 ? end - 1 : end;
				if(literalMatcher != null) {
					literalMatcher.region(start, e);
					if(!literalMatcher.find()) {
						line++;
						start = end + 1;
						continue;
					}
				}
				matcher.region(start, e);
				String text = null;
				try {
					while(matcher.find()) {
						if(text == null)
							text = content.substring(start, e);
						result.addMatch(line, matcher.start() - start, matcher.end() - start, text);
					}
				} catch (StackOverflowError tooDeep) {
					logTooDeep(line, result);
				} catch (StoppableText.Stopped stopped) {
					return;
				}
				line++;
				start = end + 1;
			}
			return;
		}

		while(start < len) {
			int end = lineEndOf(content, start);
			int e = end > start && content.charAt(end - 1) == (char) 13 ? end - 1 : end;
			searchIntoLine(line, content.substring(start, e), searchDTO, result);
			line++;
			start = end + 1;
		}
	}

	/**
	 * Use this only in case of file source: directory source will return an empty result
	 * @param source
	 * @return
	 * @throws IOException
	 * @throws ProgressBarInterruptedException
	 */
	public SearchResult searchIntoFile(File source, FileContentSearchDTO searchDTO, UpdateProgressPanel progressPanel) throws IOException, ProgressBarInterruptedException {
		return searchIntoFile(source, fileEncoding, searchDTO);
	}

	private SearchResult searchIntoFile(File source, String encoding, FileContentSearchDTO searchDTO) throws IOException {
		SearchResult result = new SearchResult(source);
		result.searchString = searchDTO.searchString;

		if(source == null || !source.exists()) {
			throw new IOException();
		} else if(!source.isFile()) {
			return result;
		}

		FileInputStream readerStream = new FileInputStream(source);
		BufferedReader reader = new BufferedReader(new InputStreamReader(readerStream, encoding), 1 << 16);

		try {
			int i = 1;
			String line;
			while ((line = reader.readLine()) != null && !stopSearch.get()) {

				// For each line use ad hoc search and update results for current file
				searchIntoLine(i, line, searchDTO, result);
				i ++;
			}

		} catch (IOException e) {
			logger.error("An error occurred while reading: " + source, e);
			throw e;

		} finally {
			reader.close();
		}

		return result;
	}

	/**
	 * Single line search function
	 */
	public void searchIntoLine(int line, String sourceLine, FileContentSearchDTO searchDTO, SearchResult result) {

		// Initialize search variables
		int index = 0;

		// Start search

		if(useInternalRegex && patternRegex != null) {

			Matcher matcher = patternRegex.matcher(stoppable(sourceLine));
			try {
				while (matcher.find())
					result.addMatch(line, matcher.start(), matcher.end(), sourceLine);
			} catch (StackOverflowError e) {
				logTooDeep(line, result);
			} catch (StoppableText.Stopped e) {
				return;
			}

		} else {
			String lineMod = searchDTO.matchCase ? sourceLine : sourceLine.toLowerCase();
			String match = searchDTO.matchCase ? searchDTO.searchString : searchDTO.searchString.toLowerCase();
			index = lineMod.indexOf(match);

			while(index >= 0) {

				// If result acceptable then add it
				result.addMatch(line, index, index + searchDTO.searchString.length(), sourceLine);
				index = lineMod.indexOf(match, index+1);
			}
		}
	}

	public static boolean isExclusionFilter(String filter) {
		boolean exclusionFilter = false;

		if(filter != null && !filter.isEmpty()) {
			exclusionFilter = filter.trim().startsWith(NEGATION_FILTER);
		}

		return exclusionFilter;
	}

	public static String[] getInclusionFileFilters(String[] filters) {
		List<String> inclusionFilters = new ArrayList<>();

		if(filters != null && filters.length > 0) {
			for(String filter : filters) {
				boolean inclusionFilter = !isExclusionFilter(filter);
				if(inclusionFilter) {
					inclusionFilters.add(filter);
				}
			}
		}

		return inclusionFilters.toArray(new String[inclusionFilters.size()]);
	}
	public static String[] getExclusionFileFilters(String[] filters) {
		List<String> exclusionFilters = new ArrayList<>();

		if(filters != null && filters.length > 0) {
			for(String filter : filters) {
				boolean exclusionFilter = isExclusionFilter(filter);
				if(exclusionFilter) {
					exclusionFilters.add(removeExclusionFlag(filter));
				}
			}
		}

		return exclusionFilters.toArray(new String[exclusionFilters.size()]);
	}

	public static String removeExclusionFlag(String filter) {

		if(isExclusionFilter(filter)) {
			return filter.trim().substring(NEGATION_FILTER.length()).trim(); // "*.java, <>*.log": the space is not part of it
		}

		return filter;
	}

	public static List<File> applyFilters(List<File> sources, FileContentSearchDTO dto){
		String[] inclusionFilters = getInclusionFileFilters(dto.fileFilters);
		String[] exclusionFilters = getExclusionFileFilters(dto.fileFilters);

		if(inclusionFilters.length == 0 && exclusionFilters.length == 0)
			return new ArrayList<>(sources);

		// the wildcards become patterns once (not once per file), and the path is the one the folder walk gave
		// (no file system access per file: with tens of thousands of files that was most of the search time)
		Pattern[] inclusion = compileWildcards(inclusionFilters);
		Pattern[] exclusion = compileWildcards(exclusionFilters);

		List<File> filtered = new ArrayList<>();
		for(File source : sources) {
			String path = source.getPath().replace(File.separatorChar, '/');

			if(inclusion.length > 0 && !matchesAny(path, inclusion))
				continue;

			if(exclusion.length > 0 && matchesAny(path, exclusion))
				continue;

			filtered.add(source);
		}

		return filtered;
	}

	/**
	 * Same wildcards as {@link StringWorker#checkWildcardMatch}: ? one optional character, * any text, on the whole path.
	 * Every other character is itself ("notes (1).txt"); on Windows upper and lower case are the same, as for its files.
	 */
	private static Pattern[] compileWildcards(String[] filters) {
		List<Pattern> patterns = new ArrayList<>();
		for(String filter : filters) {
			if(filter == null || filter.trim().isEmpty())
				continue; // an empty filter matches nothing
			boolean windows = File.separatorChar != '/';
			String wildcards = windows ? filter.trim().replace(File.separatorChar, '/') : filter.trim();
			StringBuilder regex = new StringBuilder(wildcards.indexOf('/') < 0 ? "(?:.*/)?" : ""); // without folders: also the name alone
			for(char c : wildcards.toCharArray())
				regex.append(c == '?' ? ".?" : c == '*' ? ".*?" : Pattern.quote(String.valueOf(c)));
			patterns.add(Pattern.compile(regex.toString(), windows ? Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE : 0));
		}
		return patterns.toArray(new Pattern[0]);
	}

	private static boolean matchesAny(String path, Pattern[] patterns) {
		for(Pattern pattern : patterns) {
			if(pattern.matcher(path).matches())
				return true;
		}
		return false;
	}

	/** Puts the results window (if the search found something) above the search dialog */
	public void bringResultsToFront() {
		FileSearchResultViewer viewer = resultViewer;
		if(viewer != null && viewer.isShowing()) {
			viewer.setAlwaysOnTop(true);
			viewer.toFront();
		}
	}

	public int scannedFilesTotal() {
		return totalSourcesScanned.get();
	}

	public int getOccurrencesFound() {
		int occurrences = 0;
		for(SearchResult result : results) {
			Iterator<Integer> iteratorLine = result.resultLines.keySet().iterator();

			while(iteratorLine.hasNext()) {
				Integer line = iteratorLine.next();
				int lineOccurrences = result.resultLines.get(line).size();
				occurrences += lineOccurrences;
			}
		}

		return occurrences;
	}

}
