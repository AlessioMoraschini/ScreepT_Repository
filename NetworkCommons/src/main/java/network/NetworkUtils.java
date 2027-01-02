/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
 *
 *  AM-Design-Development - (Alessio Moraschini)
 * =========================================================================================
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package network;

import various.common.light.i18n.I18n;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JProgressBar;

import org.apache.commons.net.ftp.FTPClient;

import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.ParseException;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import network.om.FtpSpeedTestOptions;
import os.commons.om.OSinfo;
import resources.GeneralConfig;
import various.common.light.network.http.HttpHelper;
import various.common.light.network.utils.IPaddressConverter;
import various.common.light.utility.log.SafeLogger;
import various.common.light.utility.manipulation.ConversionUtils;
import various.common.light.utility.primitive.DynaBoolean;
import various.common.light.utility.string.StringWorker;

public class NetworkUtils {

////////////////////////  FIELDS  ////////////////////////
	
	// KeyGenPanel logger
	static SafeLogger logger = new SafeLogger(NetworkUtils.class); 
	
	private static Vector<URI> pubIPServices;
	
	private static int timeout; // in milliseconds
	/** A server that accepts and then says nothing for this long (ms) ends the speed and latency tests */
	static int silenceLimit = 15000;
	
	private Vector<NetworkAdapter> networkAdapters;
	
	public Enumeration<NetworkInterface> networkInterfaces;
//	
////////////////////////  CONSTRUCTORS  ////////////////////////
	
	public NetworkUtils() throws IOException {
		
		//LogManager.getRootLogger().setLevel(Level.ERROR);
		retrieveAvailableAdapters();
	}
	
////////////////////////  PRIVATE METHODS  ////////////////////////
	
	private void init() throws SocketException {
		networkAdapters = new Vector<NetworkAdapter>();
		pubIPServices = getURLSservicesPUBIP();
		networkInterfaces = NetworkInterface.getNetworkInterfaces();
		timeout = GeneralConfig.NETWORK_UTILS_TIMEOUT;
	}
	
	private static Vector<URI> getURLSservicesPUBIP(){
		Vector<URI> listWS = new Vector<URI>();
		String[] propertiesVal = GeneralConfig.getPubIpProvList();
		try {
			for(String address : propertiesVal) {
				listWS.add(new URI(StringWorker.trimToEmpty(address)));
			}
		} catch (URISyntaxException e) {
			logger.error("Error in URI format", e);
		}
		
		return listWS;
	}
	
////////////////////////  PUBLIC METHODS  ////////////////////////

	public static RequestConfig configureCustomRequest(RequestConfig.Builder builder) {
		
		RequestConfig requestConfig = builder.build();
		return requestConfig;
		
	}
	
	private void retrieveAvailableAdapters() throws IOException {
		
		init();
		
		while(networkInterfaces.hasMoreElements()) {
			NetworkInterface currentInterface = networkInterfaces.nextElement();
			Enumeration<InetAddress> currentSubInterface = currentInterface.getInetAddresses();
			
			while(currentSubInterface.hasMoreElements() && currentInterface.isUp()&& !currentInterface.isLoopback()) {
				InetAddress currentInet = (InetAddress)currentSubInterface.nextElement();
				NetworkAdapter currentAdapter = new NetworkAdapter();	
				
				currentAdapter.setNetworkInterface(currentInterface);
				currentAdapter.setLocalIP(currentInet.getAddress());
				currentAdapter.setLocalMAC(currentInterface.getHardwareAddress());
				currentAdapter.setName(currentInterface.getDisplayName());
				currentAdapter.setMTU(currentInterface.getMTU());
				currentAdapter.setHostName(currentInet.getHostName());
				currentAdapter.setInetAddr(currentInet);

				networkAdapters.add(currentAdapter);
			}
			
		}
	}
	
	public String retrieveAdapterPublicIP(NetworkAdapter currentAdapter) throws IOException {
		if (currentAdapter.getLocalIP()!=null) {
			try {
				currentAdapter.setRemoteIP(retrievePublicIP(currentAdapter.getInetAddr()));
			} catch (IOException e) {
				logger.error("Unreachable network using adapter", e);
				currentAdapter.remIP = I18n.t("net.unreachable_service");
			}
		}
		return currentAdapter.remIP;
	}
	
	public static int retrieveLatency(NetworkInterface netInf) throws UnknownHostException, IOException {
		int times = 5;
		long start = System.nanoTime();
		for (int i = 0; i < times; i++) {
			InetAddress.getByName(GeneralConfig.testAddress).isReachable(netInf, 0, timeout);
		}		
		long end = System.nanoTime();
		int avg_ms = (int)((end-start)/(1000000*times));
		return avg_ms;
	}
	
	public static int retrieveLatencyV2(InetAddress localAddress) throws Exception {
		try (CloseableHttpClient httpClient = HttpClients.createSystem()) {
            // Indirizzo dell'host di test
            URI uri = new URI(GeneralConfig.testAddress);

            RequestConfig requestConfig = RequestConfig.custom()
                .setLocalAddress(localAddress)
                .setConnectTimeout(10000)
                .setSocketTimeout(silenceLimit)
                .build();

            // Crea la richiesta HTTP GET
            HttpGet httpGet = new HttpGet(uri);
            httpGet.setConfig(requestConfig);

            // Cattura il tempo di inizio
            long startTime = System.nanoTime();

            // Esegui la richiesta e cattura la risposta
            HttpResponse response = httpClient.execute(httpGet);

            // Cattura il tempo di fine
            long endTime = System.nanoTime();

            // Calcola la latenza in millisecondi
            int latency = (int) ((endTime - startTime) / 1000000);

            // Stampa la latenza
            logger.debug("Latency: " + latency + " ms");

            return latency;
        } catch (UnknownHostException e) {
            logger.error("Error: unknown address", e);
            throw e;
        } catch (IOException e) {
        	logger.error("IO Error during http request", e);
        	throw e;
        } catch (Exception e) {
        	logger.error("Unknown Error", e);
        	throw e;
        }
	}
	
	/** Upload test with no way to stop it from outside (see {@link #retrieveUpSpeedV2}) */
	public static String retrieveUpSpeed(InetAddress localAddress, FtpSpeedTestOptions testOptions, JProgressBar progress) throws Exception {
		return retrieveUpSpeedV2(new DynaBoolean() {
			@Override
			public boolean isTrue() {
				return false;
			}
		}, localAddress, testOptions, progress);
	}

	/**
	 * Upload speed: random bytes are sent with an HTTP POST to the first of the configured servers (UP_URL, then
	 * UP_URL_FALLBACK) that answers, through the network adapter selected. A small request first opens the connection
	 * (TLS handshake and slow start would otherwise be counted as slow upload), then the real payload is timed.
	 */
	public static String retrieveUpSpeedV2(DynaBoolean stopProcess, InetAddress localAddress, FtpSpeedTestOptions testOptions, JProgressBar progress) throws Exception {
		return retrieveUpSpeedV2(stopProcess, localAddress, testOptions, progress, GeneralConfig.UP_URL, GeneralConfig.UP_URL_FALLBACK);
	}

	/** Same as above, with the servers given (used by the tests with a local server) */
	public static String retrieveUpSpeedV2(DynaBoolean stopProcess, InetAddress localAddress, FtpSpeedTestOptions testOptions, JProgressBar progress, String... urls) throws Exception {
		if (progress != null) {
			progress.setIndeterminate(true);
		}
		updatePb(progress, 5);
		// a short payload is mostly connection setup: never less than 1 MB
		int size = Math.max(1024 * 1024, testOptions.upSize);
		Exception last = null;
		try {
			for (String url : urls) {
				if (url == null || url.trim().isEmpty()) {
					continue;
				}
				try {
					return uploadOnce(stopProcess, localAddress, size, progress, url.trim());
				} catch (Exception e) {
					if (stopProcess.isTrue()) {
						throw e;
					}
					last = e;
					logger.warn("Upload test failed on " + url + ", trying the next server: " + e.getMessage());
				}
			}
			throw last != null ? new IOException("Upload failed: " + (last.getMessage() != null ? last.getMessage() : last.getClass().getSimpleName()), last) : new IOException("No upload server is configured (UP_URL)");
		} finally {
			if (progress != null) {
				progress.setIndeterminate(false);
			}
			updatePb(progress, 100);
		}
	}

	private static String uploadOnce(final DynaBoolean stopProcess, InetAddress localAddress, final int size, final JProgressBar progress, String url) throws Exception {
		RequestConfig requestConfig = RequestConfig.custom()
				.setLocalAddress(localAddress)
				.setConnectTimeout(10000)
				.setSocketTimeout(90000)
				.build();
		CloseableHttpClient httpClient = HttpClients.createSystem();
		try {
			// 1) open (and keep) the connection with a tiny request
			org.apache.http.client.methods.HttpPost warmUp = new org.apache.http.client.methods.HttpPost(url);
			warmUp.setConfig(requestConfig);
			warmUp.setEntity(new org.apache.http.entity.ByteArrayEntity(new byte[1024]));
			org.apache.http.util.EntityUtils.consumeQuietly(httpClient.execute(warmUp).getEntity());
			if (progress != null) {
				progress.setIndeterminate(false);
			}
			updatePb(progress, 10);

			// 2) the timed upload: random bytes generated on the fly, progress counted while they leave
			final byte[] block = new byte[64 * 1024];
			new java.util.Random().nextBytes(block);
			final long[] sent = {0};
			java.io.InputStream payload = new java.io.InputStream() {
				@Override
				public int read() throws IOException {
					byte[] one = new byte[1];
					return read(one, 0, 1) < 0 ? -1 : (one[0] & 0xFF);
				}

				@Override
				public int read(byte[] buffer, int offset, int length) throws IOException {
					if (stopProcess.isTrue()) {
						throw new IOException("Stopped by user");
					}
					if (sent[0] >= size) {
						return -1;
					}
					int chunk = (int) Math.min(Math.min(length, block.length), size - sent[0]);
					System.arraycopy(block, 0, buffer, offset, chunk);
					sent[0] += chunk;
					updatePb(progress, 10 + (int) (sent[0] * 90 / size));
					return chunk;
				}
			};
			org.apache.http.client.methods.HttpPost post = new org.apache.http.client.methods.HttpPost(url);
			post.setConfig(requestConfig);
			post.setEntity(new org.apache.http.entity.InputStreamEntity(payload, size));
			long start = System.nanoTime();
			HttpResponse response = httpClient.execute(post);
			long end = System.nanoTime();
			int code = response.getStatusLine().getStatusCode();
			org.apache.http.util.EntityUtils.consumeQuietly(response.getEntity());
			if (code >= 400) {
				throw new IOException("The server answered HTTP " + code);
			}
			double seconds = Math.max(0.001, (end - start) / 1_000_000_000d);
			long bytesPerSecond = (long) (size / seconds);
			return ConversionUtils.coolFileSize(bytesPerSecond) + "/s  [" + ConversionUtils.coolFileSizeBits(bytesPerSecond) + "ps]";
		} finally {
			httpClient.close();
		}
	}
	
	public static String retrieveDownSpeed(InetAddress localAddress, FtpSpeedTestOptions testOptions, JProgressBar progress) throws IOException {

		if(progress != null) progress.setIndeterminate(true);
		updatePb(progress, 5);
		
		FTPClient ftpClient = ftpDOWNinit(localAddress);
		byte[] downloadedBuffer = new byte[testOptions.downSize/10];
		InputStream downStream = ftpClient.retrieveFileStream(testOptions.downFileName);
		// start download
		int read = 1;
		int i=5;
		long start = System.currentTimeMillis();	
		while (read>0) {
			read = downStream.read(downloadedBuffer);
			updatePb(progress, i);
			i+=10;
		}
		long end = System.currentTimeMillis();
		
		ftpClient.logout();
		downStream.close();
		
		int downSpeed = (int)(testOptions.downSize/((end-start)/(1000F)));
		String DOWN_Speed = ConversionUtils.coolFileSize((long)downSpeed)+"/s  ["+ConversionUtils.coolFileSizeBits((long)downSpeed)+"ps]";
		
		if(progress != null) progress.setIndeterminate(false);
		updatePb(progress, 100);
		
		return DOWN_Speed;
	}
	
	public static String retrieveDownSpeedV2(DynaBoolean stopProcess, InetAddress localAddress, FtpSpeedTestOptions testOptions, JProgressBar progressBar) throws Exception {

		if(progressBar != null) progressBar.setIndeterminate(true);
		updatePb(progressBar, 5);
		int downSpeed = 0;
		CloseableHttpClient httpClient = null;

        try {
            
         // Indirizzo dell'host di test
            URI uri = new URI(testOptions.downFileName);

            RequestConfig requestConfig = RequestConfig.custom()
                .setLocalAddress(localAddress)
                .setConnectTimeout(10000)
                .setSocketTimeout(silenceLimit)
                .build();

            httpClient = HttpClients.createSystem();

            // Crea la richiesta HTTP GET
            HttpGet httpGet = new HttpGet(uri);
            httpGet.setConfig(requestConfig);

            long startTime = System.nanoTime();
            // Esegui la richiesta e cattura la risposta
            HttpResponse response = httpClient.execute(httpGet);
            HttpEntity entity = response.getEntity();
            if(progressBar != null) progressBar.setIndeterminate(false);

            int code = response.getStatusLine().getStatusCode();
            if (code >= 400) {
            	throw new IOException("The server answered HTTP " + code);
            }

            long totalMBytesRead = 0;
            if (entity != null) {
                BufferedInputStream inputStream = new BufferedInputStream(entity.getContent());
	            byte[] data = new byte[1048576];// 1MB of buffer
	            int mbyteContent = 0;
	            while ((mbyteContent = inputStream.read(data, 0, 1048576)) != -1) {
	                totalMBytesRead += mbyteContent;
	                updatePb(progressBar, (int)(((float)totalMBytesRead)/testOptions.downSize * 100));
	                if(stopProcess.isTrue()) {
	                	break;
	                }
	            }

	            if(stopProcess.isTrue()) {
	            	throw new Exception("Stopped by user");
                }
	            
	            inputStream.close();
            }
            long endTime = System.nanoTime();
            downSpeed = (int)(totalMBytesRead/((endTime-startTime)/(1000000000F))); // what really came, it can be less than expected

        } catch (Exception e) {
            throw e;
        } finally {
        	if(httpClient != null) httpClient.close();
        	if(progressBar != null) progressBar.setIndeterminate(false);
    		updatePb(progressBar, 100);
        }
		
		return ConversionUtils.coolFileSize((long)downSpeed)+"/s  ["+ConversionUtils.coolFileSizeBits((long)downSpeed)+"ps]";
	}
	
	private static void updatePb(JProgressBar pb, int i) {
		if(pb != null) {
			pb.setValue(i);
		}
	}
	
	/** Asks the services in the order of the list, until one answers with an address */
	private static byte[] retrievePublicIP(InetAddress localAddress) throws IOException {

		RequestConfig.Builder builder = RequestConfig.custom();
		builder.setLocalAddress(localAddress);
		builder.setConnectTimeout(timeout);
		builder.setSocketTimeout(timeout);
		RequestConfig localAddressConfig = configureCustomRequest(builder);

		IOException last = null;
		try (CloseableHttpClient httpclient = HttpClients.createSystem()) {
			for (URI service : pubIPServices) {
				HttpGet request = new HttpGet(service);
				request.setConfig(localAddressConfig);
				try {
					HttpResponse response = httpclient.execute(request);
					int code = response.getStatusLine().getStatusCode();
					String responseString = EntityUtils.toString(response.getEntity(), "UTF-8");
					byte[] address = code == HttpStatus.SC_OK ? IPaddressConverter.asBytes(responseString) : null;
					if (address != null) {
						return address;
					}
					last = new IOException("No address from " + service + " (HTTP " + code + ")");
				} catch (IOException | ParseException | IllegalArgumentException e) {
					last = new IOException("No address from " + service, e);
				}
				logger.warn(last.getMessage());
			}
		}
		throw last != null ? last : new IOException("No service for the public IP is configured");
	}
	
	@SuppressWarnings("restriction")
	public static List<String> getDnsServers() {
		try {
			return sun.net.dns.ResolverConfiguration.open().nameservers();
		} catch (Throwable e) {
			logger.error("Cannot retrieve DNS servers", e);
			return new ArrayList<String>();
		}
	}
	
	public static List<String> getDnsServersUsingOSCommands(InetAddress localInterfaceAddress) {
		try {
			if(new OSinfo().isWindows()) {
				return getDnsServersForInterfaceWin(localInterfaceAddress);
			} else {
				return getDnsServersForInterfaceLinux(localInterfaceAddress);
			}
		} catch (Throwable e) {
			logger.error("Cannot retrieve DNS servers", e);
			return new ArrayList<String>();
		}
	}
	
	public static List<String> getDnsServersForInterfaceLinux(InetAddress localInterfaceAddress) throws Exception{
		List<String> dnsServers = new ArrayList<>();
		try {
            BufferedReader reader = new BufferedReader(new FileReader("/etc/resolv.conf"));
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith("nameserver")) {
                    String[] parts = line.split(" ");
                    if (parts.length > 1) {
                        dnsServers.add(parts[1]);
                    }
                }
            }

            reader.close();

        } catch (IOException e) {
            throw e;
        }
		
		return dnsServers;
	}
	
	public static List<String> getDnsServersForInterfaceWin(InetAddress localInterfaceAddress) throws Exception{
		return dnsServersIn(linesOf("ipconfig /all"), localInterfaceAddress);
	}

	private static List<String> linesOf(String command) throws IOException, InterruptedException {
		Process process = Runtime.getRuntime().exec(command);
		List<String> lines = new ArrayList<>();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
			String line;
			while ((line = reader.readLine()) != null) {
				lines.add(line);
			}
		}
		process.waitFor();
		return lines;
	}

	/** "   DNS Servers . . . : 192.168.1.1"; the other servers follow, one for each line and without a label */
	private static final Pattern IPCONFIG_LABEL = Pattern.compile("^\\s+(.+?)[\\s.]*:(?:\\s+(.*))?$");

	/**
	 * DNS servers of the adapter with this address, from "ipconfig /all". Windows translates the labels: in all its languages the one
	 * of the servers contains "DNS", and it is the only one of them with an address.
	 */
	static List<String> dnsServersIn(List<String> lines, InetAddress address) {
		List<String> servers = new ArrayList<>();
		boolean found = false;
		boolean listing = false;
		for (String line : lines) {
			if (line.trim().isEmpty()) {
				continue;
			}
			if (!Character.isWhitespace(line.charAt(0))) { // title of the next adapter
				if (found) {
					break;
				}
				servers.clear();
				listing = false;
				continue;
			}
			Matcher label = IPCONFIG_LABEL.matcher(line);
			String value = line.trim();
			if (label.matches()) {
				value = label.group(2) == null ? "" : label.group(2).trim();
				listing = label.group(1).contains("DNS");
			}
			InetAddress read = addressOf(value.replaceFirst("\\(.*", "")); // "192.168.1.50(Preferred)"
			if (read == null) {
				listing = false;
			} else if (listing) {
				servers.add(value);
			} else {
				found |= Arrays.equals(read.getAddress(), address.getAddress());
			}
		}
		return found ? servers : new ArrayList<String>();
	}

	/** The address written in the text, null if it is anything else: a name is never looked for in the network */
	private static InetAddress addressOf(String text) {
		String plain = text.trim().replaceFirst("%.*", "");
		byte[] v4 = IPaddressConverter.asBytes(plain);
		if (v4 == null && !plain.matches("[0-9A-Fa-f]*:[0-9A-Fa-f]*:[0-9A-Fa-f:.]*")) {
			return null;
		}
		try {
			return v4 != null ? InetAddress.getByAddress(v4) : InetAddress.getByName(plain);
		} catch (UnknownHostException e) {
			return null;
		}
	}
	
	private static final String LINUX_ROUTES = "/proc/net/route";

	/** Default gateway in the routing table of Linux (addresses in hexadecimal, last byte first), null when there is none */
	static String gatewayOf(java.util.List<String> routes) {
		for (String line : routes) {
			String[] columns = line.trim().split("\\s+");
			if (columns.length > 2 && columns[1].equals("00000000") && columns[2].matches("[0-9A-Fa-f]{8}") && !columns[2].equals("00000000")) {
				long address = Long.parseLong(columns[2], 16);
				return (address & 255) + "." + (address >> 8 & 255) + "." + (address >> 16 & 255) + "." + (address >> 24 & 255);
			}
		}
		return null;
	}

	/** @return null when there is no default gateway (no connection) */
	public static String getIpNetstatGateway() throws Exception {
		
		// many Linux distributions no longer have netstat
		java.io.File linuxRoutes = new java.io.File(LINUX_ROUTES);
		if (linuxRoutes.canRead()) {
			String gateway = gatewayOf(java.nio.file.Files.readAllLines(linuxRoutes.toPath()));
			if (gateway != null) {
				return gateway;
			}
		}

		return gatewayInNetstat(linesOf("netstat -rn"));
	}

	/** Gateway of the default route, whatever the language: Windows "0.0.0.0  0.0.0.0  gateway", macOS "default  gateway", Linux "0.0.0.0  gateway" */
	static String gatewayInNetstat(List<String> lines) {
		for (String line : lines) {
			String[] columns = line.trim().split("\\s+");
			if (!columns[0].equals("0.0.0.0") && !columns[0].equals("default")) {
				continue;
			}
			for (int i = 1; i < Math.min(3, columns.length); i++) {
				if (!columns[i].equals("0.0.0.0") && IPaddressConverter.asBytes(columns[i]) != null) {
					return columns[i];
				}
			}
		}
		return null;
	}
	
	private static FTPClient ftpDOWNinit(InetAddress localAddress) throws IOException {
		// force passive mode to use specified adapter
		FTPClient ftpClient = new FTPClient();
		ftpClient.setProxy(HttpHelper.getProxy());
		ftpClient.enterLocalPassiveMode();
		ftpClient.setPassiveLocalIPAddress(localAddress);
		ftpClient.connect(FtpSpeedTestOptions.HOST_FTP);
		ftpClient.login(FtpSpeedTestOptions.USER_FTP, FtpSpeedTestOptions.PSW_FTP);
		return ftpClient;
	}
	
	private static FTPClient ftpUPinit(InetAddress localAddress) throws IOException {
		// force passive mode to use specified adapter
		FTPClient ftpClient = new FTPClient();
		ftpClient.setProxy(HttpHelper.getProxy());
		ftpClient.enterLocalPassiveMode();
		ftpClient.setPassiveLocalIPAddress(localAddress);
		ftpClient.connect(FtpSpeedTestOptions.HOST_FTP);
		ftpClient.login(FtpSpeedTestOptions.USER_FTP, FtpSpeedTestOptions.PSW_FTP);
		ftpClient.changeWorkingDirectory(FtpSpeedTestOptions.UP_FOLDER);
		return ftpClient;
	}

////////////////////////  GETTERS AND SETTERS  ////////////////////////
	
	public static int getTimeout() {
		return timeout;
	}

	public static void setTimeout(int timeout) {
		NetworkUtils.timeout = timeout;
	}

	public static Vector<URI> getPubIPServices() {
		return pubIPServices;
	}

	public Vector<NetworkAdapter> getAdapters() {
		return networkAdapters;
	}

	/**
	 * @param deep false: only physical adapters with their IPv4 address; true: everything that is up (virtual, tunnels, IPv6, link-local)
	 * If no physical adapter is found, falls back to all of them so the list is never empty by mistake.
	 */
	public Vector<NetworkAdapter> getAdapters(boolean deep) {
		if (deep) {
			return networkAdapters;
		}
		Vector<NetworkAdapter> real = new Vector<NetworkAdapter>();
		for (NetworkAdapter adapter : networkAdapters) {
			if (!adapter.isVirtual() && !adapter.isSecondaryAddress()) {
				real.add(adapter);
			}
		}
		return real.isEmpty() ? networkAdapters : real;
	}

}
