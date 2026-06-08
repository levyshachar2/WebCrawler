package main;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.tinylog.Logger;
import org.tinylog.configuration.Configuration;
import com.google.gson.Gson;
import com.google.gson.stream.JsonReader;
import crawler.BreadhDepthSearchWebCrawler;
import util.ConfigurationFile;
import util.FileHandlerIO;
import util.StateHandler;
import java.io.FileNotFoundException;
import java.io.FileReader;

public class Main {
	private final static int UPPERBOUNDNUMBEROFTHREADS = 5;
	private static final String LOGFILENAME = "log.txt";
	
	public static void main(String[] args) {
		try{
			ConfigurationFile configFile = ReadInitialParams(args);
			Configuration.set("writer", "file");
			Configuration.set("writer.file", LOGFILENAME);
			Configuration.set("writer.level", configFile.getLogLevel().name().toLowerCase());
			Logger.info(configFile.toString());
			StateHandler stateHandler = new StateHandler(configFile);
			int frontierSize = stateHandler.getUrlFrontier().size();
			if (frontierSize == 0) {
				Logger.error("No URLs to crawl - check seeds and state file");
				stateHandler.flush();
				return;
			}
			int numberOfThreads = Math.min(frontierSize, UPPERBOUNDNUMBEROFTHREADS);
			ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
			for(int i=0; i< numberOfThreads ; i++){
				Runnable worker =  new BreadhDepthSearchWebCrawler(configFile.getSearchQuery(),stateHandler);				 
				executor.submit(worker);
			}	
			shutdownAndAwaitTermination(executor,stateHandler);

		}
		catch(FileNotFoundException e){
			System.err.printf("could not find file %s please check if file exists%n", args[0]);
		}
		catch(IllegalArgumentException e){
			System.err.println(e.getMessage());
		}
		catch(Exception e){
			System.err.printf("unhandled exception %s%n", e.toString());
		}


	}

	/**
	 * The function waits a given amount of time to wait until the web crawler is complete
	 * then sends interrupt when that time comes and gracefully shut it down
	 * @param pool - the pool of threads to shut down
	 * @param stateHandler - state handler for handling the state of the web crawler
	 */
	private static void shutdownAndAwaitTermination(ExecutorService pool,StateHandler stateHandler) {
		pool.shutdown();
		try {
			// Wait 60 seconds  for existing tasks to terminate
			if (!pool.awaitTermination(stateHandler.getConfigFile().getDurationOfWebCrawler(), stateHandler.getConfigFile().getTimeUnit())) {  
				pool.shutdownNow(); 

				if (!pool.awaitTermination(60, TimeUnit.SECONDS))
					System.err.println("Pool did not terminate");
			}
		} catch (InterruptedException ie) {
			pool.shutdownNow();
			Thread.currentThread().interrupt();
		}
		finally {
			stateHandler.flush();
		}
	} 
	
	/**
	 * Read the initial param from argument - the location of the configuration file
	 * @param args - arguments for the web crawler
	 * @return ConfigurationFile containing the necessary configuration for the web crawler
	 * @throws FileNotFoundException in case the configuration file doesn't exist
	 */
	private static ConfigurationFile ReadInitialParams(String[] args) throws FileNotFoundException {
		if(args.length == 0)
			throw new IllegalArgumentException("There were no arguments given , please enter a path for a valid configuration file");
		if(!FileHandlerIO.IsFileExist(args[0]))
			throw new FileNotFoundException(String.format("file %s was not found", args[0]));
		Gson gson = new Gson();
		JsonReader jsonReader = new JsonReader(new FileReader(args[0]));
		ConfigurationFile configFile = gson.fromJson(jsonReader, ConfigurationFile.class);		
		return configFile;
	}

}
