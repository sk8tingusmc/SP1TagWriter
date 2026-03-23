package densowave.com.DensoScannerSDK_demo;

import android.content.Context;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FileUtils {
	
	private static final String FILE_PATH = Environment.getExternalStorageDirectory() + "/SP1Sample/";
	private static final String FILE_EXTENSION = ".csv";
	
	/**
	 * Check file name is valid
	 * @param text file name check
	 * @return true or false
	 */
	private boolean isValidName(String text)
	{
		Pattern pattern = Pattern.compile("^(?!(?:CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\.[^.]*)?$)[^<>:\"/\\\\|?*\\x00-\\x1F]*[^<>:\"/\\\\|?*\\x00-\\x1F\\ .]$",
				Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.COMMENTS);
		Matcher matcher = pattern.matcher(text);
		boolean isMatch = matcher.matches();
		return isMatch;
	}
	
	/**
	 * Save the displayed list UII to the specified in CSV format.
	 * @param outputStream stream to write.
	 * @param listUII list data tags.
	 * @return success or failed.
	 */
	public boolean outputFile(OutputStream outputStream, ArrayList<String> listUII) {
		if(outputStream != null){
			try {
				if (listUII.size() > 0) {
					// Start write file result and implement
					for (int i = 0; i < listUII.size(); i++) {
						String strContents = String.format("%s", listUII.get(i) + ",");
						outputStream.write(strContents.getBytes());
						outputStream.write(0x0d);
					}
				}
			} catch (Exception e) {
				return false;
			}
		}
		else {
			return false;
		}
		return true;
	}
	
	/**
	 * Read all data in file master.
	 * @param fileMater file master selected.
	 * @return dataFileMaster data in file Master.
	 */
	public HashSet<String> readFileMaster (Context context,Uri fileMater) {
		HashSet<String> dataFileMaster = new HashSet<>();
		String line;
		try {
			InputStreamReader input = new InputStreamReader(context.getContentResolver().openInputStream(fileMater), "Shift-JIS");
			BufferedReader bufferedReader = new BufferedReader(input);
			while ((line = bufferedReader.readLine()) != null) {
				if (!"".equals(line)) {
					dataFileMaster.add(line.replace(",", ""));
				}
			}
			
			bufferedReader.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
		
		return dataFileMaster;
	}
	
	/**
	 * Implement write file result output.
	 * @param outputStream stream to write.
	 * @param listOrigin List data in file master.
	 * @param listRead List data when read Tags.
	 * @return success or fail.
	 */
	public boolean writeFileOutputResult (OutputStream outputStream, HashSet<String> listOrigin, HashSet<String> listRead) {
		
		// Get data uncounted for list data master and list data read.
		ArrayList<String> listUncounted = splitArray(new ArrayList<>(listOrigin), new ArrayList<>(listRead));
		// Get data unlisted for list data master and list data read.
		ArrayList<String> listUnlisted = splitArray(new ArrayList<>(listRead), new ArrayList<>(listOrigin));

		if(outputStream != null){
			try {
				// Start write file result and implement
				String strContents = String.format("%s", new SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(new Date()));
				outputStream.write(strContents.getBytes());
				outputStream.write(0x0d);
				// Write data uncounted
				strContents = String.format("%s", "# uncounted");
				outputStream.write(strContents.getBytes());
				outputStream.write(0x0d);
				for (int i = 0; i < listUncounted.size(); i++) {
					strContents = String.format("%s", listUncounted.get(i));
					outputStream.write(strContents.getBytes());
					outputStream.write(0x0d);
				}
				// Write data unlisted
				strContents = String.format("%s", "# unlisted");
				outputStream.write(strContents.getBytes());
				outputStream.write(0x0d);

				for (int i = 0; i < listUnlisted.size(); i++) {
					strContents = String.format("%s", listUnlisted.get(i));
					outputStream.write(strContents.getBytes());
					outputStream.write(0x0d);
				}
			}
			catch(Exception e){
				return false;
			}
		}
		else {
			return false;
		}

		return true;
	}
	
	/**
	 * Convert data from origin for list data uncounted and unlisted.
	 * @param listFirst List data first to process.
	 * @param listSecond List data second to process.
	 * @return list result is uncounted or unlisted.
	 */
	private ArrayList<String> splitArray (ArrayList<String> listFirst, ArrayList<String> listSecond) {
		ArrayList<String> listResult = new ArrayList<>();
		
		for (int i=0; i<listFirst.size(); i++) {
			boolean isCheck = false;
			for (int j=0; j<listSecond.size(); j++) {
				// if item in list first but not in list second
				if (listFirst.get(i).equalsIgnoreCase(listSecond.get(j))) {
					isCheck = true;
				}
			}
			if (!isCheck) {
				listResult.add(listFirst.get(i));
			}
		}
		
		return listResult;
	}
}
